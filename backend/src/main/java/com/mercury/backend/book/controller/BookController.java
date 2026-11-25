package com.mercury.backend.book.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.mercury.backend.book.domain.ListType;
import com.mercury.backend.book.dto.PopularBookResponse;
import com.mercury.backend.book.service.PopularBookService;
import com.mercury.backend.global.common.ApiResponse;
import com.mercury.backend.member.domain.AgeGroup;
import com.mercury.backend.member.domain.Gender;

import lombok.RequiredArgsConstructor;

/* [6.5] 책 API (누구나): 인기 도서(BOOK-01) */
@RestController
@RequiredArgsConstructor
public class BookController {

    private final PopularBookService popularBookService;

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
}