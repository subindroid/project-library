package com.mercury.backend.admin.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.mercury.backend.admin.dto.AdminLibraryDetailResponse;
import com.mercury.backend.admin.dto.AdminLibraryItemResponse;
import com.mercury.backend.global.common.ApiResponse;
import com.mercury.backend.global.common.PageResponse;
import com.mercury.backend.library.domain.LibraryType;
import com.mercury.backend.library.dto.GeocodeResult;
import com.mercury.backend.library.dto.LibraryCreateRequest;
import com.mercury.backend.library.dto.LibraryEditRequest;
import com.mercury.backend.library.dto.LibraryHoursRequest;
import com.mercury.backend.library.service.GeocodeService;
import com.mercury.backend.library.service.LibraryAdminService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/*
 * [8.2] 관리자 도서관 A2 (API-ADM-05·06·08, 3단계에서 07·09·18). /api/admin/** 는 SecurityConfig가 ADMIN만 들여보냄
 */
@RestController
@RequiredArgsConstructor
public class AdminLibraryController {

    private final LibraryAdminService libraryAdminService;
    private final GeocodeService geocodeService;   // [3단계]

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

    /* [3단계] API-ADM-07 POST /api/admin/libraries → 201 Created + 새 도서관 상세 */
    @PostMapping("/api/admin/libraries")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<AdminLibraryDetailResponse> create(@Valid @RequestBody LibraryCreateRequest request,
            @AuthenticationPrincipal Long adminId) {
        return ApiResponse.ok(AdminLibraryDetailResponse.from(libraryAdminService.create(request, adminId)));
    }

    /* [3단계] API-ADM-09 PUT /api/admin/libraries/{id}/hours (통째로 바꾸기, hours_manual = TRUE) */
    @PutMapping("/api/admin/libraries/{id}/hours")
    public ApiResponse<AdminLibraryDetailResponse> replaceHours(@PathVariable Long id,
            @Valid @RequestBody LibraryHoursRequest request,
            @AuthenticationPrincipal Long adminId) {
        return ApiResponse.ok(AdminLibraryDetailResponse.from(libraryAdminService.replaceHours(id, request, adminId)));
    }

    /* [3단계] API-ADM-18 GET /api/admin/geocode?address=서울 마포구 성미산로 128 → 후보 최대 5개 (저장 안 함) */
    @GetMapping("/api/admin/geocode")
    public ApiResponse<List<GeocodeResult>> geocode(@RequestParam String address) {
        return ApiResponse.ok(geocodeService.search(address));
    }
}
