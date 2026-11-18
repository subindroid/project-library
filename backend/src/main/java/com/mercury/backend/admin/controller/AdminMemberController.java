package com.mercury.backend.admin.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.mercury.backend.admin.dto.AdminMemberResponse;
import com.mercury.backend.admin.dto.RoleChangeRequest;
import com.mercury.backend.global.common.ApiResponse;
import com.mercury.backend.global.common.PageResponse;
import com.mercury.backend.member.domain.Role;
import com.mercury.backend.member.service.MemberAdminService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/*
 * 관리자 회원 관리 A4 (API-ADM-19 목록, API-ADM-23 역할 바꾸기)
 * /api/admin/** 는 SecurityConfig가 이미 ADMIN만 들여보냄 → 여기서 따로 검사 안 함
 *   로그인 안 함 401 LOGIN_REQUIRED / 일반 회원 403 FORBIDDEN (SecurityErrorHandler)
 */
@RestController
@RequiredArgsConstructor
public class AdminMemberController {

    private final MemberAdminService memberAdminService;

    /* API-ADM-19 GET /api/admin/members?keyword=&role=&page=0&size=20 */
    @GetMapping("/api/admin/members")
    public ApiResponse<PageResponse<AdminMemberResponse>> searchMembers(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Role role,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(PageResponse.of(
                memberAdminService.search(keyword, role, page, size).map(AdminMemberResponse::from)));
    }

    /* API-ADM-23 PATCH /api/admin/members/{id}/role { "role": "ADMIN" } */
    @PatchMapping("/api/admin/members/{id}/role")
    public ApiResponse<AdminMemberResponse> changeRole(@PathVariable Long id,
            @Valid @RequestBody RoleChangeRequest request,
            @AuthenticationPrincipal Long myId) {   // 지금 로그인한 관리자의 회원 번호
        return ApiResponse.ok(AdminMemberResponse.from(memberAdminService.changeRole(id, request.role(), myId)));
    }
}