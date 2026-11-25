package com.mercury.backend.readinglog.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.readinglog.dto.BookReviewSummary;
import com.mercury.backend.readinglog.dto.MyReadingLogResponse;
import com.mercury.backend.readinglog.dto.ReviewResponse;
import com.mercury.backend.readinglog.repository.ReadingLogRepository;

import lombok.RequiredArgsConstructor;

/*
 * [6.5] 별점·리뷰 읽기 (다른 패키지가 reading_log를 볼 때 여기로, 패키지 개편안 규칙)
 * 6.6에서 내 서재 목록·리뷰 전체(BOOK-04)·방금 올라온 리뷰(BOOK-07)도 여기에 더해요
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReadingLogQueryService {

    private final ReadingLogRepository readingLogRepository;

    /* 책 상세(BOOK-03)용. memberId = 로그인한 회원 번호, 비로그인이면 null */
    public BookReviewSummary summarize(String isbn13, Long memberId) {
        Double average = readingLogRepository.averageRating(isbn13);
        Double rounded = average == null ? null : Math.round(average * 10) / 10.0;     // 4.5833 → 4.6
        long reviewCount = readingLogRepository.countByIsbn13AndReviewIsNotNull(isbn13);

        if (memberId == null) {
            return new BookReviewSummary(rounded, reviewCount, null, List.of());   // 비회원: 평균·수만
        }
        MyReadingLogResponse mine = readingLogRepository.findByMemberIdAndIsbn13(memberId, isbn13)
                .map(MyReadingLogResponse::from)
                .orElse(null);
        List<ReviewResponse> latest = readingLogRepository
                .findTop3ByIsbn13AndReviewIsNotNullOrderByCreatedAtDescIdDesc(isbn13).stream()
                .map(ReviewResponse::from)
                .toList();
        return new BookReviewSummary(rounded, reviewCount, mine, latest);
    }
}
