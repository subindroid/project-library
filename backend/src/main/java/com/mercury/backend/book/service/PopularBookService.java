package com.mercury.backend.book.service;

import java.time.LocalDate;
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

    private LocalDate firstPeriodStart(ListType type, LocalDate baseDate, AgeGroup age, Gender gen) {
        return popularityRepository
                .findByListTypeAndBaseDateAndAgeGroupAndGenderOrderBySeqAsc(type, baseDate, age, gen, PageRequest.of(0, 1))
                .getContent().stream().findFirst().map(BookPopularity::getPeriodStart).orElse(null);
    }

    /* 순위 줄 + 책. 책 줄은 FK라 꼭 있지만, 혹시 없으면 제목만 비워서 보냄 */
    private static PopularBookResponse.Item toItem(BookPopularity row, Book book) {
        if (book == null) {
            return new PopularBookResponse.Item(row.getRanking(), row.getIsbn13(), null, null, null);
        }
        return new PopularBookResponse.Item(row.getRanking(), row.getIsbn13(), book.getTitle(), book.getAuthor(),
                book.getCoverUrl());
    }

    private static BusinessException invalid(String field) {
        return new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", field));
    }
}