package com.mercury.backend.readinglog.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.mercury.backend.global.common.ApiResponse;
import com.mercury.backend.global.common.PageResponse;
import com.mercury.backend.readinglog.dto.MyReadingLogResponse;
import com.mercury.backend.readinglog.dto.ReadingLogCreateRequest;
import com.mercury.backend.readinglog.dto.ReadingLogItemResponse;
import com.mercury.backend.readinglog.dto.ReadingLogUpdateRequest;
import com.mercury.backend.readinglog.service.ReadingLogQueryService;
import com.mercury.backend.readinglog.service.ReadingLogService;

import lombok.RequiredArgsConstructor;

/*
 * [6.6] 내 서재 API (API-LOG-01~04). 회원만, 비로그인이면 401 LOGIN_REQUIRED
 * 회원 번호는 요청 주소·몸통에서 받지 않고 로그인 세션에서만 꺼내요 → 남의 서재는 건드릴 방법이 없음
 */
@RestController
@RequiredArgsConstructor
public class ReadingLogController {

    private final ReadingLogService readingLogService;
    private final ReadingLogQueryService readingLogQueryService;

    /* API-LOG-01 GET /api/me/reading-logs?page=0&size=20 내 서재 목록 (최근에 읽은 것부터) */
    @GetMapping("/api/me/reading-logs")
    public ApiResponse<PageResponse<ReadingLogItemResponse>> getMyLogs(@AuthenticationPrincipal Long memberId,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return ApiResponse.ok(readingLogQueryService.getMyLogs(memberId, page, size));
    }

    /* API-LOG-02 POST /api/me/reading-logs { isbn13, rating, review } */
    @PostMapping("/api/me/reading-logs")
    public ApiResponse<MyReadingLogResponse> create(@AuthenticationPrincipal Long memberId,
            @RequestBody ReadingLogCreateRequest request) {
        return ApiResponse.ok(readingLogService.create(memberId, request));
    }

    /* API-LOG-03 PATCH /api/me/reading-logs/{id} { rating?, review? } (review: null = 리뷰 글만 지움) */
    @PatchMapping("/api/me/reading-logs/{id}")
    public ApiResponse<MyReadingLogResponse> update(@AuthenticationPrincipal Long memberId,
            @PathVariable Long id, @RequestBody ReadingLogUpdateRequest request) {
        return ApiResponse.ok(readingLogService.update(memberId, id, request));
    }

    /* API-LOG-04 DELETE /api/me/reading-logs/{id} → data: null */
    @DeleteMapping("/api/me/reading-logs/{id}")
    public ApiResponse<Void> delete(@AuthenticationPrincipal Long memberId, @PathVariable Long id) {
        readingLogService.delete(memberId, id);
        return ApiResponse.ok(null);
    }
}
