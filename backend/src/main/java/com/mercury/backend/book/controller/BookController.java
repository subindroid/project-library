package com.mercury.backend.book.controller;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.mercury.backend.book.domain.ListType;
import com.mercury.backend.book.dto.BookDetailResponse;
import com.mercury.backend.book.dto.BookSearchResponse;
import com.mercury.backend.book.dto.HoldingResponse;
import com.mercury.backend.book.dto.PopularBookResponse;
import com.mercury.backend.book.dto.TodayBookResponse;
import com.mercury.backend.book.service.BookDetailService;
import com.mercury.backend.book.service.BookSearchService;
import com.mercury.backend.book.service.HoldingService;
import com.mercury.backend.book.service.PopularBookService;
import com.mercury.backend.book.service.TodayBookService;
import com.mercury.backend.global.common.ApiResponse;
import com.mercury.backend.member.domain.AgeGroup;
import com.mercury.backend.member.domain.Gender;

import lombok.RequiredArgsConstructor;

/*
 * [6.5] 책 API (누구나): 인기 도서(BOOK-01), 책 상세(BOOK-03), 소장 도서관(BOOK-05)
 * [6.6] 오늘의 책(API-BOOK-06) 더함. [BOOK-06] 제목·저자 책 검색(API-BOOK-02) 더함. 리뷰 전체(BOOK-04)·방금 올라온 리뷰(BOOK-07)는 readinglog의 ReviewController
 */
@RestController
@RequiredArgsConstructor
public class BookController {

    private final PopularBookService popularBookService;
    private final BookDetailService bookDetailService;
    private final HoldingService holdingService;
    private final TodayBookService todayBookService;
    private final BookSearchService bookSearchService;   // [BOOK-06]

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
     * [6.6] API-BOOK-06 GET /api/books/today 오늘의 책 (누구나, 모두 같은 책)
     * 뽑을 책이 없으면(인기 수집 전) data: null
     * 주의: /api/books/{isbn13} 과 모양이 비슷하지만 스프링은 글자가 딱 맞는 today를 먼저 골라요
     */
    @GetMapping("/api/books/today")
    public ApiResponse<TodayBookResponse> getTodayBook() {
        return ApiResponse.ok(todayBookService.getToday());
    }

    /*
     * [BOOK-06] API-BOOK-02 GET /api/books/search?query=모순&page=0&size=20 제목·저자 책 검색 (누구나, S14)
     * 카카오 정확도순 그대로. 다음 쪽이 있으면 hasNext = true
     * 검색어 없음·100자 넘음·page 0~49 밖·size 1~50 밖 → 400, 카카오 실패·오늘 몫 다 씀 → 502
     * 주의: /api/books/{isbn13} 과 모양이 비슷하지만 스프링은 글자가 딱 맞는 search를 먼저 골라요 (today와 같음)
     */
    @GetMapping("/api/books/search")
    public ApiResponse<BookSearchResponse> searchBooks(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return ApiResponse.ok(bookSearchService.search(query, page, size));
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

    /*
     * API-BOOK-05 GET /api/books/{isbn13}/libraries?lat=37.56&lng=126.97 소장 도서관
     * 누구나. 위치를 허용했으면 lat·lng (가까운 순 + 거리), 로그인했으면 favorite 채움
     * 8초 넘음·몫 다 씀·오류도 200 + data.status (오류 응답이 아님)
     * [7.1] 마법사(AI 추천 결과)에서 오면 &days=WEEKDAY,SAT&slots=EVENING 도 와요
     *       → 줄마다 openAtChosenTime(고른 시간에 열림)·visitable(고른 시간에 갈 수 있어요) 배지. 안 오면 null·false
     */
    @GetMapping("/api/books/{isbn13}/libraries")
    public ApiResponse<HoldingResponse> getHoldings(@PathVariable String isbn13,
            @RequestParam(required = false) Double lat,
            @RequestParam(required = false) Double lng,
            @RequestParam(required = false) List<String> days,
            @RequestParam(required = false) List<String> slots,
            @AuthenticationPrincipal Long memberId) {
        return ApiResponse.ok(holdingService.getHoldings(isbn13, lat, lng, days, slots, memberId));
    }
}
