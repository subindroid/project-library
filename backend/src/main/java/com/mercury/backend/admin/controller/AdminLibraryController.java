package com.mercury.backend.admin.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.mercury.backend.admin.dto.AdminLibraryDetailResponse;
import com.mercury.backend.admin.dto.AdminLibraryItemResponse;
import com.mercury.backend.global.common.ApiResponse;
import com.mercury.backend.global.common.PageResponse;
import com.mercury.backend.library.domain.LibraryType;
import com.mercury.backend.library.dto.LibraryEditRequest;
import com.mercury.backend.library.service.LibraryAdminService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/*
 * [8.2] 관리자 도서관 A2 (API-ADM-05·06·08). /api/admin/** 는 SecurityConfig가 ADMIN만 들여보냄
 */
@RestController
@RequiredArgsConstructor
public class AdminLibraryController {

    private final LibraryAdminService libraryAdminService;

    /*
     * API-ADM-05 GET /api/admin/libraries?keyword=&districtCode=&type=&active=&parseFail=&page=0&size=20
     * active: 없으면 전부, false = 숨긴 것만 / parseFail=true = 운영시간 해석 실패만 (ADM-01 "파싱 실패 목록")
     */
    @GetMapping("/api/admin/libraries")
    public ApiResponse<PageResponse<AdminLibraryItemResponse>> search(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String districtCode,
            @RequestParam(required = false) LibraryType type,
            @RequestParam(required = false) Boolean active,
            @RequestParam(defaultValue = "false") boolean parseFail,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(PageResponse.of(
                libraryAdminService.search(keyword, districtCode, type, active, parseFail, page, size)
                        .map(AdminLibraryItemResponse::from)));
    }

    /* API-ADM-06 GET /api/admin/libraries/{id} */
    @GetMapping("/api/admin/libraries/{id}")
    public ApiResponse<AdminLibraryDetailResponse> detail(@PathVariable Long id) {
        return ApiResponse.ok(AdminLibraryDetailResponse.from(libraryAdminService.detail(id)));
    }

    /* API-ADM-08 PATCH /api/admin/libraries/{id} (보낸 칸만, 숨김은 { "active": false }) */
    @PatchMapping("/api/admin/libraries/{id}")
    public ApiResponse<AdminLibraryDetailResponse> update(@PathVariable Long id,
            @Valid @RequestBody LibraryEditRequest request,
            @AuthenticationPrincipal Long adminId) {
        return ApiResponse.ok(AdminLibraryDetailResponse.from(libraryAdminService.update(id, request, adminId)));
    }
}
