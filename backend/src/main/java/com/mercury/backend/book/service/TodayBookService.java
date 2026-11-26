package com.mercury.backend.book.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.random.RandomGenerator;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import com.mercury.backend.book.domain.BookPopularity;
import com.mercury.backend.book.domain.ListType;
import com.mercury.backend.book.domain.TodayBook;
import com.mercury.backend.book.dto.TodayBookResponse;
import com.mercury.backend.book.repository.BookPopularityRepository;
import com.mercury.backend.book.repository.BookRepository;
import com.mercury.backend.book.repository.TodayBookRepository;
import com.mercury.backend.member.domain.AgeGroup;
import com.mercury.backend.member.domain.Gender;

import lombok.RequiredArgsConstructor;

/*
 * [6.6] API-BOOK-06 오늘의 책 (API v2 방식, 11/25 수빈 OK)
 *   1) today_book에 오늘 줄이 있으면 그 책
 *   2) 없으면(0시 작업 실패·서버 꺼짐 등) 지금 뽑아 저장: 인기 대출 ALL/ALL 최신 100권에서 랜덤,
 *      최근 7일 안에 나온 책 빼고 (TodayBookPicker)
 *   3) 동시에 두 요청이 뽑으면 기본 키(pick_date)가 한 줄만 남기고, 진 쪽은 남은 줄을 다시 읽어요
 *   4) 인기 수집을 한 번도 안 해서 뽑을 책이 없으면 data: null → 화면은 말풍선을 숨겨요 [제안]
 * 0시 작업(TodayBookScheduler)도 pickIfAbsent를 불러요
 */
@Service
@RequiredArgsConstructor
public class TodayBookService {

    static final int RECENT_DAYS = 7;          // 최근 7일 안에 나온 책은 다시 안 뽑음

    private final TodayBookRepository todayBookRepository;
    private final BookPopularityRepository bookPopularityRepository;
    private final BookRepository bookRepository;
    private final TodayBookWriter todayBookWriter;
    private final Clock clock;
    private final RandomGenerator random = RandomGenerator.getDefault();

    /* API-BOOK-06. 뽑을 책이 없으면 null */
    public TodayBookResponse getToday() {
        LocalDate today = LocalDate.now(clock);
        return pickIfAbsent(today)
                .flatMap(bookRepository::findById)        // 책 줄은 FK라서 늘 있어요
                .map(book -> TodayBookResponse.of(today, book))
                .orElse(null);
    }

    /* 이 날짜의 책 ISBN. 없으면 뽑아 저장. 뽑을 책이 없으면 빈 값 */
    public Optional<String> pickIfAbsent(LocalDate date) {
        Optional<String> saved = todayBookRepository.findById(date).map(TodayBook::getIsbn13);
        if (saved.isPresent()) {
            return saved;
        }
        Optional<String> picked = pick(date);
        if (picked.isEmpty()) {
            return Optional.empty();
        }
        try {
            todayBookWriter.insert(date, picked.get(), LocalDateTime.now(clock));
            return picked;
        } catch (DataIntegrityViolationException e) {
            // 그사이 다른 요청이 먼저 넣음 → 그 책을 씀 (모두 같은 책)
            return todayBookRepository.findById(date).map(TodayBook::getIsbn13);
        }
    }

    /* 후보 100권 + 최근 7일 → 랜덤 1권 */
    private Optional<String> pick(LocalDate date) {
        Optional<LocalDate> baseDate = bookPopularityRepository.findLatestBaseDate(ListType.POPULAR, AgeGroup.ALL,
                Gender.ALL);
        if (baseDate.isEmpty()) {
            return Optional.empty();
        }
        List<String> candidates = bookPopularityRepository
                .findTop100ByListTypeAndBaseDateAndAgeGroupAndGenderOrderBySeqAsc(ListType.POPULAR, baseDate.get(),
                        AgeGroup.ALL, Gender.ALL)
                .stream()
                .map(BookPopularity::getIsbn13)
                .toList();
        List<String> recent = todayBookRepository.findIsbnsSince(date.minusDays(RECENT_DAYS));
        return TodayBookPicker.pick(candidates, recent, random);
    }
}
