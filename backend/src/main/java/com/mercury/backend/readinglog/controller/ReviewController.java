package com.mercury.backend.readinglog.controller;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.mercury.backend.global.common.ApiResponse;
import com.mercury.backend.global.common.PageResponse;
import com.mercury.backend.readinglog.domain.ReviewSort;
import com.mercury.backend.readinglog.dto.RecentReviewResponse;
import com.mercury.backend.readinglog.dto.ReviewResponse;
import com.mercury.backend.readinglog.service.ReadingLogQueryService;

import lombok.RequiredArgsConstructor;

/*
 * [6.6] 리뷰 보기 API: 리뷰 전체(BOOK-04, 회원만) + 방금 올라온 리뷰(BOOK-07, 누구나)
 * 주소가 /api/books/... 인데 왜 readinglog 패키지? 리뷰 = reading_log 표라서 (책 상세의 평균 별점도 여기에 물어봐요)
 * BookController의 /api/books/{isbn13} 과 주소가 겹치지 않아요: 이건 끝에 /reviews 가 더 붙어서 다른 주소예요
 */
@RestController
@RequiredArgsConstructor
public class ReviewController {

    private final ReadingLogQueryService readingLogQueryService;

    /* API-BOOK-04 GET /api/books/{isbn13}/reviews?sort=LATEST&page=0&size=20 (비회원 401) */
    @GetMapping("/api/books/{isbn13}/reviews")
    public ApiResponse<PageResponse<ReviewResponse>> getBookReviews(@PathVariable String isbn13,
            @AuthenticationPrincipal Long memberId,
            @RequestParam(required = false) ReviewSort sort,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return ApiResponse.ok(readingLogQueryService.getBookReviews(isbn13, memberId, sort, page, size));
    }

    /* API-BOOK-07 GET /api/reviews/recent?size=3 (누구나, 비회원은 글·쓴 사람 가림) */
    @GetMapping("/api/reviews/recent")
    public ApiResponse<List<RecentReviewResponse>> getRecentReviews(@AuthenticationPrincipal Long memberId,
            @RequestParam(required = false) Integer size) {
        return ApiResponse.ok(readingLogQueryService.getRecentReviews(memberId, size));
    }
}
