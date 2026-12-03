package com.mercury.backend.notification.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.mercury.backend.global.common.ApiResponse;
import com.mercury.backend.global.common.PageResponse;
import com.mercury.backend.notification.dto.NoticeDetailResponse;
import com.mercury.backend.notification.dto.NoticeListItemResponse;
import com.mercury.backend.notification.service.NoticeService;

import lombok.RequiredArgsConstructor;

/*
 * [8.3] S16 공지사항·홈 공지 (API-COMMON-05). 누구나 (SecurityConfig의 anyRequest().permitAll())
 */
@RestController
@RequiredArgsConstructor
public class NoticeController {

    private final NoticeService noticeService;

    /* GET /api/notices?page=0&size=20 → { items: [{ id, title, createdAt }], page, size, totalCount } */
    @GetMapping("/api/notices")
    public ApiResponse<PageResponse<NoticeListItemResponse>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(PageResponse.of(noticeService.getPublicList(page, size).map(NoticeListItemResponse::from)));
    }

    /* GET /api/notices/{id} → { id, title, content, createdAt } / 숨김·없음 404 NOTICE_NOT_FOUND */
    @GetMapping("/api/notices/{id}")
    public ApiResponse<NoticeDetailResponse> detail(@PathVariable Long id) {
        return ApiResponse.ok(NoticeDetailResponse.from(noticeService.getPublic(id)));
    }
}
