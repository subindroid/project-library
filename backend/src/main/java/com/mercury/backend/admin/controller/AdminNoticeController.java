package com.mercury.backend.admin.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.mercury.backend.admin.dto.AdminNoticeResponse;
import com.mercury.backend.global.common.ApiResponse;
import com.mercury.backend.global.common.PageResponse;
import com.mercury.backend.notification.dto.NoticeCreateRequest;
import com.mercury.backend.notification.dto.NoticeEditRequest;
import com.mercury.backend.notification.service.NoticeService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/*
 * [8.3] 관리자 공지 A5 (API-ADM-15). /api/admin/** 는 SecurityConfig가 ADMIN만 들여보냄
 * 2단계에서 공지 전체 푸시(ADM-16) 주소 1개를 여기에 더해요
 */
@RestController
@RequiredArgsConstructor
public class AdminNoticeController {

    private final NoticeService noticeService;

    /* GET /api/admin/notices?keyword=&page=0&size=20 (숨긴 것도, 최신순) */
    @GetMapping("/api/admin/notices")
    public ApiResponse<PageResponse<AdminNoticeResponse>> search(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(PageResponse.of(noticeService.adminSearch(keyword, page, size).map(AdminNoticeResponse::from)));
    }

    /* GET /api/admin/notices/{id} */
    @GetMapping("/api/admin/notices/{id}")
    public ApiResponse<AdminNoticeResponse> detail(@PathVariable Long id) {
        return ApiResponse.ok(AdminNoticeResponse.from(noticeService.get(id)));
    }

    /* POST /api/admin/notices → 201 + 새 공지 */
    @PostMapping("/api/admin/notices")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<AdminNoticeResponse> create(@Valid @RequestBody NoticeCreateRequest request,
            @AuthenticationPrincipal Long adminId) {      // 로그인한 관리자의 회원 번호
        return ApiResponse.ok(AdminNoticeResponse.from(noticeService.create(request, adminId)));
    }

    /* PATCH /api/admin/notices/{id} (보낸 칸만) */
    @PatchMapping("/api/admin/notices/{id}")
    public ApiResponse<AdminNoticeResponse> edit(@PathVariable Long id, @Valid @RequestBody NoticeEditRequest request,
            @AuthenticationPrincipal Long adminId) {
        return ApiResponse.ok(AdminNoticeResponse.from(noticeService.edit(id, request, adminId)));
    }

    /* DELETE /api/admin/notices/{id} → { success:true, data:null } */
    @DeleteMapping("/api/admin/notices/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        noticeService.delete(id);
        return ApiResponse.ok(null);
    }
}
