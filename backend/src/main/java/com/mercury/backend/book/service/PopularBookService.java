package com.mercury.backend.book.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.book.domain.Book;
import com.mercury.backend.book.domain.BookPopularity;
import com.mercury.backend.book.domain.ListType;
import com.mercury.backend.book.dto.PopularBookResponse;
import com.mercury.backend.book.repository.BookPopularityRepository;
import com.mercury.backend.book.repository.BookRepository;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.member.domain.AgeGroup;
import com.mercury.backend.member.domain.Gender;

import lombok.RequiredArgsConstructor;

/*
 * [6.5] API-BOOK-01 인기 도서 조회 (6.4가 모아 둔 book_popularity를 읽기만)
 * - 인기 대출: 고른 연령대·성별 묶음의 가장 최근 기준일
 * - 급상승: 연령·성별 없음(전체·전체로 저장돼 있음), 가장 최근 하루 (최대 5권)
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PopularBookService {

    static final int DEFAULT_SIZE = 20;
    static final int MAX_SIZE = 100;

    private final BookPopularityRepository popularityRepository;
    private final BookRepository bookRepository;

    public PopularBookResponse getPopularBooks(ListType listType, AgeGroup ageGroup, Gender gender,
            Integer page, Integer size) {
        ListType type = listType == null ? ListType.POPULAR : listType;
        int p = page == null ? 0 : page;
        int s = size == null ? DEFAULT_SIZE : size;
        if (p < 0) {
            throw invalid("page");
        }
        if (s < 0 || s > MAX_SIZE) {
            throw invalid("size");
        }

        // 급상승은 연령·성별 값을 무시 (보내도 전체로 찾음)
        boolean popular = type == ListType.POPULAR;
        AgeGroup age = popular && ageGroup != null ? ageGroup : AgeGroup.ALL;
        Gender gen = popular && gender != null ? gender : Gender.ALL;

        Optional<LocalDate> latest = popularityRepository.findLatestBaseDate(type, age, gen);
        if (latest.isEmpty()) {     // 아직 한 번도 수집 안 됨
            return new PopularBookResponse(type, popular ? age : null, popular ? gen : null, null, null,
                    List.of(), p, s, 0);
        }
        LocalDate baseDate = latest.get();

        if (s == 0) {               // size=0: 몇 권인지만 (API 0-3)
            long count = popularityRepository.countByListTypeAndBaseDateAndAgeGroupAndGender(type, baseDate, age, gen);
            LocalDate periodStart = popular ? firstPeriodStart(type, baseDate, age, gen) : null;
            return new PopularBookResponse(type, age, gen, periodStart, baseDate, List.of(), p, s, count)
                    .withoutAgeGenderIfTrending();
        }

        Page<BookPopularity> rows = popularityRepository.findByListTypeAndBaseDateAndAgeGroupAndGenderOrderBySeqAsc(
                type, baseDate, age, gen, PageRequest.of(p, s));

        // 이 페이지 책들을 한 번에 읽음 (줄마다 읽으면 쿼리가 size번 나감)
        List<String> isbns = rows.getContent().stream().map(BookPopularity::getIsbn13).toList();
        Map<String, Book> books = bookRepository.findAllById(isbns).stream()
                .collect(Collectors.toMap(Book::getIsbn13, Function.identity()));

        List<PopularBookResponse.Item> items = rows.getContent().stream()
                .map(r -> toItem(r, books.get(r.getIsbn13())))
                .toList();
        LocalDate periodStart = rows.getContent().isEmpty() ? null : rows.getContent().getFirst().getPeriodStart();
        if (periodStart == null && popular) {
            periodStart = firstPeriodStart(type, baseDate, age, gen);   // 페이지가 비어도 기간은 보여 줌
        }
        return new PopularBookResponse(type, age, gen, periodStart, baseDate, items, p, s, rows.getTotalElements())
                .withoutAgeGenderIfTrending();
    }

    /*
     * [7.1] AI 추천이 5권을 못 채웠을 때 쓸 후보: 인기 대출 전체 연령·전체 성별(ALL/ALL) 최신 묶음 앞 100권 (AI-05 ⑤)
     * 순위 순서 그대로. 인기 수집을 한 번도 안 했으면 빈 목록
     */
    @Transactional(readOnly = true)
    public List<Book> latestAllBooks() {
        Optional<LocalDate> baseDate = popularityRepository.findLatestBaseDate(ListType.POPULAR, AgeGroup.ALL,
                Gender.ALL);
        if (baseDate.isEmpty()) {
            return List.of();
        }
        List<String> isbns = popularityRepository.findTop100ByListTypeAndBaseDateAndAgeGroupAndGenderOrderBySeqAsc(
                ListType.POPULAR, baseDate.get(), AgeGroup.ALL, Gender.ALL).stream()
                .map(BookPopularity::getIsbn13)
                .distinct()
                .toList();
        Map<String, Book> books = bookRepository.findAllById(isbns).stream()
                .collect(Collectors.toMap(Book::getIsbn13, Function.identity()));
        return isbns.stream().map(books::get).filter(b -> b != null).toList();   // 순위 순서 유지 (책 줄은 FK라 늘 있음)
    }

    private LocalDate firstPeriodStart(ListType type, LocalDate baseDate, AgeGroup age, Gender gen) {
        return popularityRepository
                .findByListTypeAndBaseDateAndAgeGroupAndGenderOrderBySeqAsc(type, baseDate, age, gen, PageRequest.of(0, 1))
                .getContent().stream().findFirst().map(BookPopularity::getPeriodStart).orElse(null);
    }

    /* 순위 줄 + 책. 책 줄은 FK라 꼭 있지만, 혹시 없으면 제목만 비워서 보냄 */
    private static PopularBookResponse.Item toItem(BookPopularity row, Book book) {
        int ranking = displayRanking(row);
        if (book == null) {
            return new PopularBookResponse.Item(ranking, row.getIsbn13(), null, null, null);
        }
        return new PopularBookResponse.Item(ranking, row.getIsbn13(), book.getTitle(), book.getAuthor(),
                book.getCoverUrl());
    }

    /*
     * [6.6 5단계] 화면에 보여 줄 순위 (승은 #75 리뷰)
     * - 인기 대출: 정보나루 순위(ranking) 그대로. 대출 수가 같으면 같은 순위(공동 3위)가 맞아요
     * - 급상승: 저장한 ranking은 정보나루 baseWeekRank = "이번 주 전체 대출 순위"(예: 67, 90, 54)라서
     *   급상승 TOP5의 1~5위가 아니에요. 정보나루가 급상승 정도(difference) 큰 순으로 주니까
     *   그날 받은 순서(seq 1~5)가 곧 급상승 순위예요 → seq를 돌려줘요
     *   DB 값(ranking = baseWeekRank, 규칙 P8)은 그대로 둬요. 나중에 "이번 주 전체 67위" 같은 정보로 쓸 수 있게
     */
    static int displayRanking(BookPopularity row) {
        return row.getListType() == ListType.TRENDING ? row.getSeq() : row.getRanking();
    }

    private static BusinessException invalid(String field) {
        return new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", field));
    }

    /* [7.5] NOTI-02: 인기 대출(POPULAR)을 마지막으로 수집한 시각. 한 번도 안 했으면 빈 값 */
    public Optional<LocalDateTime> latestPopularCollectedAt() {
        return popularityRepository.findLatestCollectedAt(ListType.POPULAR);
    }
}
