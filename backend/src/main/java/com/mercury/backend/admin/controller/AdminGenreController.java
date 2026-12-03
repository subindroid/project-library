package com.mercury.backend.admin.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.mercury.backend.admin.dto.AdminGenreKeywordResponse;
import com.mercury.backend.admin.dto.AdminGenreResponse;
import com.mercury.backend.genre.dto.GenreCreateRequest;
import com.mercury.backend.genre.dto.GenreEditRequest;
import com.mercury.backend.genre.dto.KeywordCreateRequest;
import com.mercury.backend.genre.dto.KeywordEditRequest;
import com.mercury.backend.genre.service.GenreAdminService;
import com.mercury.backend.global.common.ApiResponse;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/*
 * [8.3] 관리자 장르 A5 (API-ADM-14) + [5단계] 키워드 칩 (API-ADM-22)
 * 장르 지우기(DELETE)는 없어요 (API v2에 없음, 지우면 칩도 같이 사라져서)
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

    /* [5단계] GET /api/admin/genres/{id}/keywords → [{ id, genreId, keyword, sortOrder, … }] (칩 순서) */
    @GetMapping("/api/admin/genres/{id}/keywords")
    public ApiResponse<List<AdminGenreKeywordResponse>> keywords(@PathVariable Integer id) {
        return ApiResponse.ok(genreAdminService.keywords(id).stream().map(AdminGenreKeywordResponse::from).toList());
    }

    /* [5단계] POST /api/admin/genres/{id}/keywords → 201 */
    @PostMapping("/api/admin/genres/{id}/keywords")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<AdminGenreKeywordResponse> addKeyword(@PathVariable Integer id,
            @Valid @RequestBody KeywordCreateRequest request, @AuthenticationPrincipal Long adminId) {
        return ApiResponse.ok(AdminGenreKeywordResponse.from(genreAdminService.addKeyword(id, request, adminId)));
    }

    /* [5단계] PATCH /api/admin/genre-keywords/{id} (주소에 장르가 없는 이유: 칩 번호만으로 하나가 정해져서, API v2 그대로) */
    @PatchMapping("/api/admin/genre-keywords/{id}")
    public ApiResponse<AdminGenreKeywordResponse> editKeyword(@PathVariable Integer id,
            @Valid @RequestBody KeywordEditRequest request, @AuthenticationPrincipal Long adminId) {
        return ApiResponse.ok(AdminGenreKeywordResponse.from(genreAdminService.editKeyword(id, request, adminId)));
    }

    /* [5단계] DELETE /api/admin/genre-keywords/{id} (마지막 칩이면 400 {field:"lastKeyword"}) */
    @DeleteMapping("/api/admin/genre-keywords/{id}")
    public ApiResponse<Void> deleteKeyword(@PathVariable Integer id) {
        genreAdminService.deleteKeyword(id);
        return ApiResponse.ok(null);
    }
}
