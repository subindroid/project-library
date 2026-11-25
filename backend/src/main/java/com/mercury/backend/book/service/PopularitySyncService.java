package com.mercury.backend.book.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.book.domain.Book;
import com.mercury.backend.book.domain.BookPopularity;
import com.mercury.backend.book.domain.BookSource;
import com.mercury.backend.book.dto.BookHint;
import com.mercury.backend.book.dto.NewBookData;
import com.mercury.backend.book.dto.PopularitySyncResult;
import com.mercury.backend.book.dto.RankList;
import com.mercury.backend.book.repository.BookPopularityRepository;
import com.mercury.backend.book.repository.BookRepository;

import lombok.RequiredArgsConstructor;

/*
 * [6.4] 인기대출·급상승 순위를 DB에 반영 (규칙 P4·P5·P9·P10)
 * 한 트랜잭션: 중간에 실패하면 새 책도 순위도 전부 되돌려서 지난 데이터가 그대로 남아요 (NFR-02)
 * 외부 API(카카오)는 여기 들어오기 전에 다 불러 놨어요 → 트랜잭션이 길어지지 않게
 */
@Service
@RequiredArgsConstructor
public class PopularitySyncService {

    static final int KEEP_MONTHS = 3;    // 최근 3개월만 남김 (ERD 4-13, 규칙 7장)

    private final BookRepository bookRepository;
    private final BookPopularityRepository popularityRepository;

    @Transactional
    public PopularitySyncResult apply(List<RankList> lists, List<NewBookData> newBooks,
            Map<String, BookHint> hints, LocalDateTime now) {
        // 1) 처음 보는 책 넣기 (순위 줄이 FK로 book을 가리켜서 먼저)
        List<Book> books = new ArrayList<>();
        for (NewBookData d : newBooks) {
            books.add(d.source() == BookSource.KAKAO
                    ? Book.fromKakao(d.isbn13(), d.title(), d.author(), d.publisher(), d.coverUrl(), d.description(),
                            d.pubYear(), d.classNo(), d.className(), now)
                    : Book.fromD4l(d.isbn13(), d.title(), d.author(), d.publisher(), d.pubYear(), d.classNo(),
                            d.className(), now));
        }
        bookRepository.saveAll(books);

        // 2) 이미 있던 책은 빈칸만 채우기 (P5). 바뀐 엔티티는 트랜잭션 끝에 저절로 UPDATE (변경 감지)
        int filled = 0;
        for (Book book : bookRepository.findAllById(hints.keySet())) {
            BookHint h = hints.get(book.getIsbn13());
            if (h != null && book.fillMissing(h.pubYear(), h.classNo(), h.className())) {
                filled++;
            }
        }
        bookRepository.flush();   // 책을 먼저 DB에 보내 둠 → 아래 순위 INSERT가 FK에 안 걸림

        // 3) 묶음마다 지우고 다시 넣기 (같은 날 두 번 돌려도 같은 결과, P9)
        int saved = 0;
        for (RankList list : lists) {
            popularityRepository.deleteSnapshot(list.listType(), list.baseDate(), list.ageGroup(), list.gender());
            List<BookPopularity> rows = list.ranks().stream()
                    .map(r -> BookPopularity.of(list.listType(), list.baseDate(), list.periodStart(), list.ageGroup(),
                            list.gender(), r.seq(), r.ranking(), r.isbn13(), r.loanCount(), now))
                    .toList();
            popularityRepository.saveAll(rows);
            saved += rows.size();
        }

        // 4) 3개월 넘은 순위 지우기 (P10)
        LocalDate before = now.toLocalDate().minusMonths(KEEP_MONTHS);
        int deleted = popularityRepository.deleteOlderThan(before);

        return new PopularitySyncResult(saved, books.size(), filled, deleted);
    }
}