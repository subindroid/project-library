package com.mercury.backend.book.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import com.mercury.backend.book.domain.Book;
import com.mercury.backend.book.domain.BookPopularity;
import com.mercury.backend.book.domain.ListType;
import com.mercury.backend.book.domain.TodayBook;
import com.mercury.backend.book.dto.TodayBookResponse;
import com.mercury.backend.book.repository.BookPopularityRepository;
import com.mercury.backend.book.repository.BookRepository;
import com.mercury.backend.book.repository.TodayBookRepository;
import com.mercury.backend.member.domain.AgeGroup;
import com.mercury.backend.member.domain.Gender;

import jakarta.persistence.EntityManager;

/* [6.6] BOOK-06 오늘의 책 흐름. 가짜는 인터페이스에만 (저장소, EntityManager) */
class TodayBookServiceTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 25, 0, 1);
    private static final LocalDate TODAY = NOW.toLocalDate();
    private static final LocalDate BASE = LocalDate.of(2026, 11, 4);
    private static final String ISBN = "9788936434120";

    private final TodayBookRepository todayBookRepository = mock(TodayBookRepository.class);
    private final BookPopularityRepository popularityRepository = mock(BookPopularityRepository.class);
    private final BookRepository bookRepository = mock(BookRepository.class);
    private final EntityManager entityManager = mock(EntityManager.class);
    private final Clock clock = Clock.fixed(ZonedDateTime.of(NOW, SEOUL).toInstant(), SEOUL);
    private final TodayBookService service = new TodayBookService(todayBookRepository, popularityRepository,
            bookRepository, new TodayBookWriter(entityManager), clock);

    TodayBookServiceTest() {
        when(bookRepository.findById(ISBN)).thenReturn(Optional.of(
                Book.fromKakao(ISBN, "소년이 온다", "한강", "창비", "https://img/1.jpg", null, null, null, null, NOW)));
    }

    @Test
    void 오늘_줄이_있으면_그_책이고_다시_뽑지_않는다() {
        when(todayBookRepository.findById(TODAY)).thenReturn(Optional.of(TodayBook.of(TODAY, ISBN, NOW)));

        TodayBookResponse res = service.getToday();

        assertThat(res).isEqualTo(new TodayBookResponse(TODAY, ISBN, "소년이 온다", "한강", "https://img/1.jpg"));
        verify(entityManager, never()).persist(any());
    }

    @Test
    void 오늘_줄이_없으면_인기_ALL_ALL에서_뽑아_저장() {
        when(todayBookRepository.findById(TODAY)).thenReturn(Optional.empty());
        popularList(ISBN);

        TodayBookResponse res = service.getToday();

        assertThat(res.isbn13()).isEqualTo(ISBN);
        assertThat(res.date()).isEqualTo(TODAY);
        verify(entityManager).persist(any(TodayBook.class));
        verify(todayBookRepository).findIsbnsSince(LocalDate.of(2026, 11, 18));   // 오늘 - 7일부터
    }

    @Test
    void 인기_수집_전이면_null() {
        when(todayBookRepository.findById(TODAY)).thenReturn(Optional.empty());
        when(popularityRepository.findLatestBaseDate(ListType.POPULAR, AgeGroup.ALL, Gender.ALL))
                .thenReturn(Optional.empty());

        assertThat(service.getToday()).isNull();
    }

    @Test
    void 동시에_뽑아_기본_키에_걸리면_먼저_들어간_책을_쓴다() {
        String other = "9791190090018";
        when(todayBookRepository.findById(TODAY))
                .thenReturn(Optional.empty())                                    // 처음 볼 때는 없었는데
                .thenReturn(Optional.of(TodayBook.of(TODAY, other, NOW)));       // 넣으려니 누가 먼저 넣음
        popularList(ISBN);
        doThrow(new DataIntegrityViolationException("pk")).when(entityManager).persist(any());

        assertThat(service.pickIfAbsent(TODAY)).contains(other);
    }

    private void popularList(String... isbns) {
        when(popularityRepository.findLatestBaseDate(ListType.POPULAR, AgeGroup.ALL, Gender.ALL))
                .thenReturn(Optional.of(BASE));
        List<BookPopularity> rows = new ArrayList<>();
        for (int i = 0; i < isbns.length; i++) {
            rows.add(BookPopularity.of(ListType.POPULAR, BASE, BASE.minusDays(29), AgeGroup.ALL, Gender.ALL, i + 1,
                    i + 1, isbns[i], 100, NOW));
        }
        when(popularityRepository.findTop100ByListTypeAndBaseDateAndAgeGroupAndGenderOrderBySeqAsc(ListType.POPULAR,
                BASE, AgeGroup.ALL, Gender.ALL)).thenReturn(rows);
    }
}
