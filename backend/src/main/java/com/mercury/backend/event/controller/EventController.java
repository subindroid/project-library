package com.mercury.backend.event.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import com.mercury.backend.event.dto.EventDetailResponse;
import com.mercury.backend.event.dto.EventItemResponse;
import com.mercury.backend.event.dto.EventSearchCondition;
import com.mercury.backend.event.service.EventQueryService;
import com.mercury.backend.global.common.ApiResponse;
import com.mercury.backend.global.common.PageResponse;

import lombok.RequiredArgsConstructor;

/* [6.3] 행사 API (누구나) */
@RestController
@RequiredArgsConstructor
public class EventController {

    private final EventQueryService eventQueryService;

    /*
     * API-EVT-01 GET /api/events?kind=EVENT&status=ONGOING&target=CHILD&fee=FREE&libraryId=12&page=0&size=20
     * S1 "이번 주 책 행사 N개" = ?kind=EVENT&status=ONGOING&size=0 의 totalCount
     * @ModelAttribute = 주소 뒤 ?값들을 EventSearchCondition record 칸 이름에 맞춰 채워 줌 (5.4 도서관 목록과 같은 방식)
     */
    @GetMapping("/api/events")
    public ApiResponse<PageResponse<EventItemResponse>> getEvents(@ModelAttribute EventSearchCondition condition) {
        return ApiResponse.ok(eventQueryService.getEvents(condition));
    }

    /* API-EVT-02 GET /api/events/{id} 행사 상세 */
    @GetMapping("/api/events/{id}")
    public ApiResponse<EventDetailResponse> getEvent(@PathVariable Long id) {
        return ApiResponse.ok(eventQueryService.getEvent(id));
    }
}