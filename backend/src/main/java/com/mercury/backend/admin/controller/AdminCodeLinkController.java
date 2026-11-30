package com.mercury.backend.admin.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.mercury.backend.admin.dto.AdminCodeLinkResponse;
import com.mercury.backend.global.common.ApiResponse;
import com.mercury.backend.global.common.PageResponse;
import com.mercury.backend.library.domain.ExternalSource;
import com.mercury.backend.library.domain.ReviewReason;
import com.mercury.backend.library.dto.CodeLinkActionRequest;
import com.mercury.backend.library.service.CodeLinkAdminService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/*
 * [8.2] 관리자 코드 연결·승인 A2 (API-ADM-10·11). /api/admin/** 는 ADMIN만
 * 화면은 REJECT(해제) 전에 확인 창을 띄워요 (ADM-03, API 초안 2장)
 */
@RestController
@RequiredArgsConstructor
public class AdminCodeLinkController {

    private final CodeLinkAdminService codeLinkAdminService;

    /* API-ADM-10 GET /api/admin/code-links?source=SEOUL&reason=CHANGED&page=0&size=20 */
    @GetMapping("/api/admin/code-links")
    public ApiResponse<PageResponse<AdminCodeLinkResponse>> needReview(
            @RequestParam(required = false) ExternalSource source,
            @RequestParam(required = false) ReviewReason reason,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(PageResponse.of(
                codeLinkAdminService.needReview(source, reason, page, size).map(AdminCodeLinkResponse::from)));
    }

    /* API-ADM-11 PATCH /api/admin/code-links/{id} { "action": "CONFIRM" | "CHANGE" | "REJECT" | "ACKNOWLEDGE" | "APPLY" } */
    @PatchMapping("/api/admin/code-links/{id}")
    public ApiResponse<AdminCodeLinkResponse> handle(@PathVariable Long id,
            @Valid @RequestBody CodeLinkActionRequest request,
            @AuthenticationPrincipal Long adminId) {
        return ApiResponse.ok(AdminCodeLinkResponse.from(codeLinkAdminService.handle(id, request, adminId)));
    }
}
