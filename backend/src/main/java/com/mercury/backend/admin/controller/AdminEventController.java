package com.mercury.backend.admin.controller;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.mercury.backend.admin.dto.AdminEventResponse;
import com.mercury.backend.event.domain.MatchStatus;
import com.mercury.backend.event.dto.EventEditRequest;
import com.mercury.backend.event.service.EventAdminService;
import com.mercury.backend.global.common.ApiResponse;
import com.mercury.backend.global.common.PageResponse;

import lombok.RequiredArgsConstructor;
import tools.jackson.databind.JsonNode;

/*
 * [8.2] 관리자 행사 A3 (API-ADM-12·13). /api/admin/** 는 ADMIN만
 * ADM-01 "미매칭 행사" = ?matchStatus=UNMATCHED, "요금 빈칸" = ?feeUnknown=true (API v2 2-8 아래 메모)
 */
@RestController
@RequiredArgsConstructor
public class AdminEventController {

    private final EventAdminService eventAdminService;

    /* API-ADM-12 GET /api/admin/events?keyword=&matchStatus=&feeUnknown=&libraryId=&from=2026-12-01&to=&hidden=&page=0&size=20 */
    @GetMapping("/api/admin/events")
    public ApiResponse<PageResponse<AdminEventResponse>> search(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) MatchStatus matchStatus,
            @RequestParam(defaultValue = "false") boolean feeUnknown,
            @RequestParam(required = false) Long libraryId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Boolean hidden,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(PageResponse.of(
                eventAdminService.search(keyword, matchStatus, feeUnknown, libraryId, from, to, hidden, page, size)
                        .map(AdminEventResponse::from)));
    }

    /* API-ADM-13 PATCH /api/admin/events/{id} (보낸 칸만. null을 보내면 비우기, EventEditRequest 주석) */
    @PatchMapping("/api/admin/events/{id}")
    public ApiResponse<AdminEventResponse> edit(@PathVariable Long id, @RequestBody JsonNode body,
            @AuthenticationPrincipal Long adminId) {
        return ApiResponse.ok(AdminEventResponse.from(eventAdminService.edit(id, EventEditRequest.from(body), adminId)));
    }
}
