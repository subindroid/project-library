package com.mercury.backend.admin.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.mercury.backend.admin.dto.AdminGenreResponse;
import com.mercury.backend.genre.dto.GenreCreateRequest;
import com.mercury.backend.genre.dto.GenreEditRequest;
import com.mercury.backend.genre.service.GenreAdminService;
import com.mercury.backend.global.common.ApiResponse;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/*
 * [8.3] 관리자 장르 A5 (API-ADM-14). 지우기(DELETE)는 없어요 (API v2에 없음, 지우면 칩도 같이 사라져서)
 * 5단계에서 키워드 칩(ADM-22) 주소 4개를 여기에 더해요
 */
@RestController
@RequiredArgsConstructor
public class AdminGenreController {

    private final GenreAdminService genreAdminService;

    /* GET /api/admin/genres → [{ id, name, sortOrder, kdcPrefixes, keywordCount, … }] (쪽 나누기 없음) */
    @GetMapping("/api/admin/genres")
    public ApiResponse<List<AdminGenreResponse>> list() {
        return ApiResponse.ok(genreAdminService.list().stream().map(AdminGenreResponse::from).toList());
    }

    /* POST /api/admin/genres → 201 */
    @PostMapping("/api/admin/genres")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<AdminGenreResponse> create(@Valid @RequestBody GenreCreateRequest request,
            @AuthenticationPrincipal Long adminId) {
        return ApiResponse.ok(AdminGenreResponse.from(genreAdminService.create(request, adminId)));
    }

    /* PATCH /api/admin/genres/{id} (보낸 칸만) */
    @PatchMapping("/api/admin/genres/{id}")
    public ApiResponse<AdminGenreResponse> edit(@PathVariable Integer id, @Valid @RequestBody GenreEditRequest request,
            @AuthenticationPrincipal Long adminId) {
        return ApiResponse.ok(AdminGenreResponse.from(genreAdminService.edit(id, request, adminId)));
    }
}
