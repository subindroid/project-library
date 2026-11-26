package com.mercury.backend.readinglog.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Map;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import com.mercury.backend.book.service.BookDetailService;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.readinglog.dto.MyReadingLogResponse;
import com.mercury.backend.readinglog.dto.ReadingLogCreateRequest;
import com.mercury.backend.readinglog.dto.ReadingLogUpdateRequest;
import com.mercury.backend.readinglog.repository.ReadingLogRepository;
import com.mercury.backend.sync.rule.D4lBookRules;

import lombok.RequiredArgsConstructor;

/*
 * [6.6] 내 서재 쓰기: 읽었어요(LOG-02)·고치기(LOG-03)·빼기(LOG-04)
 *
 * 순서 (LOG-02)
 *   1) 로그인 확인 → 2) 값 검사(ISBN 모양, 별점, 리뷰 300자, 금칙어) → 3) 이미 있으면 409
 *   4) book에 없으면 카카오에서 받아 저장(BookDetailService.findOrFetch) → 5) 저장(ReadingLogWriter)
 *   3)을 4)보다 먼저 하는 이유: 이미 있는 책이면 카카오를 부를 필요가 없어서 (카카오 하루 몫 아끼기)
 *
 * 이 클래스에는 @Transactional이 없어요. 4)에서 카카오를 부를 수 있어서, 쓰기는 ReadingLogWriter에 맡겨요
 */
@Service
@RequiredArgsConstructor
public class ReadingLogService {

    private final ReadingLogRepository readingLogRepository;
    private final ReadingLogWriter readingLogWriter;
    private final ForbiddenWordChecker forbiddenWordChecker;
    private final BookDetailService bookDetailService;
    private final Clock clock;

    /* API-LOG-02 읽었어요 + 별점(필수)·리뷰(선택) */
    public MyReadingLogResponse create(Long memberId, ReadingLogCreateRequest request) {
        requireLogin(memberId);
        String isbn13 = request.isbn13() == null ? null : request.isbn13().strip();   // " 978…" 같은 앞뒤 공백 정리
        if (!D4lBookRules.validIsbn13(isbn13)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", "isbn13"));
        }
        int rating = ReadingLogRules.checkRating(request.rating());
        String review = checkReview(request.review());

        if (readingLogRepository.existsByMemberIdAndIsbn13(memberId, isbn13)) {
            throw new BusinessException(ErrorCode.READING_LOG_DUPLICATED);
        }
        bookDetailService.findOrFetch(isbn13);          // 카카오도 모르는 ISBN이면 404 BOOK_NOT_FOUND
        try {
            return readingLogWriter.insert(memberId, isbn13, rating, review, now());
        } catch (DataIntegrityViolationException e) {
            // 3)과 5) 사이에 같은 책이 먼저 들어감 (버튼 두 번 누름 등) → UQ에 걸림
            throw new BusinessException(ErrorCode.READING_LOG_DUPLICATED);
        }
    }

    /* API-LOG-03 별점·리뷰 고치기 (보낸 칸만). 남의 기록·없는 번호는 404 NOT_FOUND */
    public MyReadingLogResponse update(Long memberId, Long logId, ReadingLogUpdateRequest request) {
        requireLogin(memberId);
        Integer rating = request.getRating() == null ? null : ReadingLogRules.checkRating(request.getRating());
        String review = request.reviewSent() ? checkReview(request.getReview()) : null;
        return readingLogWriter.update(memberId, logId, rating, request.reviewSent(), review,
                now());
    }

    /* API-LOG-04 서재에서 빼기. 남의 기록·없는 번호는 404 NOT_FOUND */
    public void delete(Long memberId, Long logId) {
        requireLogin(memberId);
        readingLogWriter.delete(memberId, logId);
    }

    /* 리뷰: 공백 정리·300자 검사 → 금칙어 검사 (빈 글이면 null이라 금칙어 검사도 안 함) */
    private String checkReview(String raw) {
        String review = ReadingLogRules.normalizeReview(raw);
        if (review != null && forbiddenWordChecker.containsForbiddenWord(review)) {
            throw new BusinessException(ErrorCode.FORBIDDEN_WORD);
        }
        return review;
    }

    /*
     * 지금 시각을 초까지만 (DB DATETIME은 초까지라서). 안 자르면 저장 직후 응답은 "20:11:00.123456789",
     * 다시 읽으면 "20:11:00"으로 모양이 달라져요
     */
    private LocalDateTime now() {
        return LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
    }

    /* SecurityConfig는 /api/me/** 를 막지 않아서(anyRequest permitAll) 여기서 401 (5.7 즐겨찾기와 같음) */
    static void requireLogin(Long memberId) {
        if (memberId == null) {
            throw new BusinessException(ErrorCode.LOGIN_REQUIRED);
        }
    }
}