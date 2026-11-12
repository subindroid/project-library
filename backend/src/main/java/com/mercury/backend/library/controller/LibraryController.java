package com.mercury.backend.library.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import com.mercury.backend.global.common.ApiResponse;
import com.mercury.backend.global.common.PageResponse;
import com.mercury.backend.library.dto.LibraryDetailResponse;
import com.mercury.backend.library.dto.LibrarySearchCondition;
import com.mercury.backend.library.dto.LibrarySummaryResponse;
import com.mercury.backend.library.service.LibraryQueryService;

import lombok.RequiredArgsConstructor;

/* 도서관 API (누구나) */
@RestController
@RequiredArgsConstructor
public class LibraryController {

    private final LibraryQueryService libraryQueryService;

    /* API-LIB-01 GET /api/libraries?keyword=&district=&days=&from=&to=&quick=&type=&lat=&lng=&radiusKm=&sort=&page=&size= */
    @GetMapping("/api/libraries")
    public ApiResponse<PageResponse<LibrarySummaryResponse>> searchLibraries(
            @ModelAttribute LibrarySearchCondition condition) {
        return ApiResponse.ok(libraryQueryService.searchLibraries(condition));
    }

    /* API-LIB-03 GET /api/libraries/{id} 도서관 상세 */
    @GetMapping("/api/libraries/{id}")
    public ApiResponse<LibraryDetailResponse> getLibrary(@PathVariable Long id) {
        return ApiResponse.ok(libraryQueryService.getLibrary(id));
    }
}