package com.mercury.backend.book.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import com.mercury.backend.book.domain.Book;
import com.mercury.backend.book.domain.BookPopularity;
import com.mercury.backend.book.domain.ListType;
import com.mercury.backend.book.dto.PopularBookResponse;
import com.mercury.backend.book.repository.BookPopularityRepository;
import com.mercury.backend.book.repository.BookRepository;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.member.domain.AgeGroup;
import com.mercury.backend.member.domain.Gender;

/* [6.5] BOOK-01 인기 도서 조회. 저장소는 가짜(Mockito, 인터페이스라 수빈 PC에서도 됨) */
class PopularBookServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 23, 3, 0);
    private final BookPopularityRepository popularityRepository = mock(BookPopularityRepository.class);
    private final BookRepository bookRepository = mock(BookRepository.class);
    private final PopularBookService service = new PopularBookService(popularityRepository, bookRepository);

    @Test
    void 인기_대출은_고른_연령_성별의_최근_목록() {
        LocalDate base = LocalDate.of(2026, 11, 22);
        when(popularityRepository.findLatestBaseDate(ListType.POPULAR, AgeGroup.TWENTIES, Gender.FEMALE))
                .thenReturn(Optional.of(base));
        BookPopularity row = BookPopularity.of(ListType.POPULAR, base, base.minusDays(29), AgeGroup.TWENTIES,
                Gender.FEMALE, 1, 1, "9788936434120", 108, NOW);
        when(popularityRepository.findByListTypeAndBaseDateAndAgeGroupAndGenderOrderBySeqAsc(eq(ListType.POPULAR),
                eq(base), eq(AgeGroup.TWENTIES), eq(Gender.FEMALE), any()))
                .thenReturn(new PageImpl<>(List.of(row), PageRequest.of(0, 20), 100));
        when(bookRepository.findAllById(anyList())).thenReturn(List.of(
                Book.fromD4l("9788936434120", "소년이 온다", "한강", "창비", 2014, "813.7", null, NOW)));

        PopularBookResponse res = service.getPopularBooks(ListType.POPULAR, AgeGroup.TWENTIES, Gender.FEMALE, 0, 20);

        assertThat(res.baseDate()).isEqualTo(base);
        assertThat(res.periodStart()).isEqualTo(LocalDate.of(2026, 10, 24));
        assertThat(res.totalCount()).isEqualTo(100);
        assertThat(res.items()).containsExactly(
                new PopularBookResponse.Item(1, "9788936434120", "소년이 온다", "한강", null));
    }

    @Test
    void 급상승은_연령_성별을_무시하고_null로_돌려줌() {
        LocalDate base = LocalDate.of(2026, 11, 22);
        when(popularityRepository.findLatestBaseDate(ListType.TRENDING, AgeGroup.ALL, Gender.ALL))
                .thenReturn(Optional.of(base));
        when(popularityRepository.findByListTypeAndBaseDateAndAgeGroupAndGenderOrderBySeqAsc(eq(ListType.TRENDING),
                eq(base), eq(AgeGroup.ALL), eq(Gender.ALL), any()))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 5), 0));

        PopularBookResponse res = service.getPopularBooks(ListType.TRENDING, AgeGroup.TEENS, Gender.MALE, 0, 5);

        assertThat(res.ageGroup()).isNull();
        assertThat(res.gender()).isNull();
        assertThat(res.periodStart()).isNull();
        assertThat(res.baseDate()).isEqualTo(base);
    }

    @Test
    void 수집_전이면_빈_목록() {
        when(popularityRepository.findLatestBaseDate(any(), any(), any())).thenReturn(Optional.empty());
        PopularBookResponse res = service.getPopularBooks(null, null, null, null, null);
        assertThat(res.listType()).isEqualTo(ListType.POPULAR);
        assertThat(res.ageGroup()).isEqualTo(AgeGroup.ALL);
        assertThat(res.baseDate()).isNull();
        assertThat(res.items()).isEmpty();
        assertThat(res.size()).isEqualTo(20);
    }

    @Test
    void size가_0이면_권수만() {
        LocalDate base = LocalDate.of(2026, 11, 22);
        when(popularityRepository.findLatestBaseDate(ListType.TRENDING, AgeGroup.ALL, Gender.ALL))
                .thenReturn(Optional.of(base));
        when(popularityRepository.countByListTypeAndBaseDateAndAgeGroupAndGender(ListType.TRENDING, base,
                AgeGroup.ALL, Gender.ALL)).thenReturn(5L);
        PopularBookResponse res = service.getPopularBooks(ListType.TRENDING, null, null, 0, 0);
        assertThat(res.totalCount()).isEqualTo(5);
        assertThat(res.items()).isEmpty();
    }

    @Test
    void size가_100을_넘거나_page가_음수면_400() {
        assertThatThrownBy(() -> service.getPopularBooks(null, null, null, 0, 101)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.getPopularBooks(null, null, null, -1, 20)).isInstanceOf(BusinessException.class);
    }

    @Test
    void 급상승_순위는_정보나루_baseWeekRank가_아니라_받은_순서() {
        // [6.6 5단계] 샘플 hotTrend_ok 2026-10-29: 1번째 책 baseWeekRank 67, 2번째 90
        LocalDate base = LocalDate.of(2026, 10, 29);
        when(popularityRepository.findLatestBaseDate(ListType.TRENDING, AgeGroup.ALL, Gender.ALL))
                .thenReturn(Optional.of(base));
        List<BookPopularity> rows = List.of(
                BookPopularity.of(ListType.TRENDING, base, null, AgeGroup.ALL, Gender.ALL, 1, 67, "9788936434120", null, NOW),
                BookPopularity.of(ListType.TRENDING, base, null, AgeGroup.ALL, Gender.ALL, 2, 90, "9791190090018", null, NOW));
        when(popularityRepository.findByListTypeAndBaseDateAndAgeGroupAndGenderOrderBySeqAsc(eq(ListType.TRENDING),
                eq(base), eq(AgeGroup.ALL), eq(Gender.ALL), any()))
                .thenReturn(new PageImpl<>(rows, PageRequest.of(0, 5), 2));
        when(bookRepository.findAllById(anyList())).thenReturn(List.of());

        PopularBookResponse res = service.getPopularBooks(ListType.TRENDING, null, null, 0, 5);

        assertThat(res.items()).extracting(PopularBookResponse.Item::ranking).containsExactly(1, 2);
    }

    @Test
    void 인기_대출_순위는_정보나루_순위_그대로_공동_순위도() {
        LocalDate base = LocalDate.of(2026, 11, 22);
        BookPopularity third = BookPopularity.of(ListType.POPULAR, base, base.minusDays(29), AgeGroup.ALL, Gender.ALL,
                4, 3, "9788936434120", 50, NOW);      // seq 4번째 줄이지만 공동 3위
        assertThat(PopularBookService.displayRanking(third)).isEqualTo(3);
    }

    @Test
    void AI_채우기_후보는_ALL_ALL_최신_묶음_순위_순서() {
        LocalDate base = LocalDate.of(2026, 11, 22);
        when(popularityRepository.findLatestBaseDate(ListType.POPULAR, AgeGroup.ALL, Gender.ALL))
                .thenReturn(Optional.of(base));
        when(popularityRepository.findTop100ByListTypeAndBaseDateAndAgeGroupAndGenderOrderBySeqAsc(ListType.POPULAR,
                base, AgeGroup.ALL, Gender.ALL)).thenReturn(List.of(
                        BookPopularity.of(ListType.POPULAR, base, null, AgeGroup.ALL, Gender.ALL, 1, 1, "9788936434120", 9, NOW),
                        BookPopularity.of(ListType.POPULAR, base, null, AgeGroup.ALL, Gender.ALL, 2, 2, "9791161571188", 8, NOW)));
        when(bookRepository.findAllById(anyList())).thenReturn(List.of(      // DB는 순서를 안 지켜 줘요
                Book.fromD4l("9791161571188", "불편한 편의점", "김호연", "나무옆의자", 2021, null, null, NOW),
                Book.fromD4l("9788936434120", "소년이 온다", "한강", "창비", 2014, null, null, NOW)));

        assertThat(service.latestAllBooks()).extracting(Book::getTitle).containsExactly("소년이 온다", "불편한 편의점");
    }

    @Test
    void AI_채우기_후보는_수집_전이면_빈_목록() {
        when(popularityRepository.findLatestBaseDate(ListType.POPULAR, AgeGroup.ALL, Gender.ALL))
                .thenReturn(Optional.empty());
        assertThat(service.latestAllBooks()).isEmpty();
    }
}
