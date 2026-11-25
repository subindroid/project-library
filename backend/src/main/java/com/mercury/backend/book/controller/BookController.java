package com.mercury.backend.book.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.mercury.backend.book.domain.ListType;
import com.mercury.backend.book.dto.BookDetailResponse;
import com.mercury.backend.book.dto.PopularBookResponse;
import com.mercury.backend.book.service.BookDetailService;
import com.mercury.backend.book.service.PopularBookService;
import com.mercury.backend.global.common.ApiResponse;
import com.mercury.backend.member.domain.AgeGroup;
import com.mercury.backend.member.domain.Gender;

import lombok.RequiredArgsConstructor;

/* [6.5] 책 API (누구나): 인기 도서(BOOK-01), 책 상세(BOOK-03) */
@RestController
@RequiredArgsConstructor
public class BookController {

    private final PopularBookService popularBookService;
    private final BookDetailService bookDetailService;

    /*
     * API-BOOK-01 GET /api/books/popular?listType=POPULAR&ageGroup=TWENTIES&gender=FEMALE&page=0&size=20
     * 이상한 값(listType=ABC)은 GlobalExceptionHandler가 400 INVALID_INPUT으로 바꿔 줌
     */
    @GetMapping("/api/books/popular")
    public ApiResponse<PopularBookResponse> getPopularBooks(
            @RequestParam(required = false) ListType listType,
            @RequestParam(required = false) AgeGroup ageGroup,
            @RequestParam(required = false) Gender gender,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return ApiResponse.ok(popularBookService.getPopularBooks(listType, ageGroup, gender, page, size));
    }

    /*
     * API-BOOK-03 GET /api/books/{isbn13} 책 상세
     * 누구나. 로그인했으면 memberId가 들어와서 내 기록·최신 리뷰 3개를 채움 (비로그인은 평균·수만)
     * 주의: /api/books/popular 보다 아래에 있어도 괜찮아요. 스프링은 글자가 딱 맞는 주소(popular)를 먼저 골라요
     */
    @GetMapping("/api/books/{isbn13}")
    public ApiResponse<BookDetailResponse> getBook(@PathVariable String isbn13,
            @AuthenticationPrincipal Long memberId) {
        return ApiResponse.ok(bookDetailService.getBook(isbn13, memberId));
    }
}
