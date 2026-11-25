package com.mercury.backend.readinglog.dto;

import java.util.List;

/*
 * [6.5] 책 상세에 붙는 별점·리뷰 묶음 (book 패키지가 readinglog에 물어보고 받는 값)
 * ratingAverage: 소수 첫째 자리(4.6), 기록이 없으면 null
 * myReadingLog: 비로그인이거나 기록이 없으면 null
 * latestReviews: 회원만 최신 3개, 비회원은 [] (BOOK-05 ③)
 */
public record BookReviewSummary(
        Double ratingAverage,
        long reviewCount,
        MyReadingLogResponse myReadingLog,
        List<ReviewResponse> latestReviews) {
}
