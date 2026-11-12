package com.mercury.backend.library.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import com.mercury.backend.global.common.ApiResponse;
import com.mercury.backend.library.dto.LibraryDetailResponse;
import com.mercury.backend.library.service.LibraryQueryService;

import lombok.RequiredArgsConstructor;

/* 도서관 API (누구나). 목록·마커(LIB-01·02)는 PR ②에서 여기에 추가 */
@RestController
@RequiredArgsConstructor
public class LibraryController {

    private final LibraryQueryService libraryQueryService;

    /* API-LIB-03 GET /api/libraries/{id} 도서관 상세 */
    @GetMapping("/api/libraries/{id}")
    public ApiResponse<LibraryDetailResponse> getLibrary(@PathVariable Long id) {
        return ApiResponse.ok(libraryQueryService.getLibrary(id));
    }
}