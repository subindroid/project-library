package com.mercury.backend.member.controller;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mercury.backend.global.common.ApiResponse;
import com.mercury.backend.member.dto.FavoriteChangeResponse;
import com.mercury.backend.member.dto.FavoriteLibraryResponse;
import com.mercury.backend.member.service.FavoriteService;

import lombok.RequiredArgsConstructor;

/* 즐겨찾기 API (API-FAV-01~03). 회원만, 비로그인이면 401 LOGIN_REQUIRED */
@RestController
@RequiredArgsConstructor
public class FavoriteController {

    private final FavoriteService favoriteService;

    /* API-FAV-01 GET /api/me/favorites */
    @GetMapping("/api/me/favorites")
    public ApiResponse<List<FavoriteLibraryResponse>> getFavorites(@AuthenticationPrincipal Long memberId) {
        return ApiResponse.ok(favoriteService.getFavorites(memberId));
    }

    /* API-FAV-02 PUT /api/me/favorites/{libraryId} 추가 (이미 있으면 그대로) */
    @PutMapping("/api/me/favorites/{libraryId}")
    public ApiResponse<FavoriteChangeResponse> add(@AuthenticationPrincipal Long memberId,
            @PathVariable Long libraryId) {
        return ApiResponse.ok(favoriteService.add(memberId, libraryId));
    }

    /* API-FAV-03 DELETE /api/me/favorites/{libraryId} 해제 (없어도 200) */
    @DeleteMapping("/api/me/favorites/{libraryId}")
    public ApiResponse<FavoriteChangeResponse> remove(@AuthenticationPrincipal Long memberId,
            @PathVariable Long libraryId) {
        return ApiResponse.ok(favoriteService.remove(memberId, libraryId));
    }
}