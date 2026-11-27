package com.mercury.backend.ai.controller;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.mercury.backend.ai.dto.AiSearchRequest;
import com.mercury.backend.ai.dto.AiSearchResponse;
import com.mercury.backend.ai.service.AiSearchService;
import com.mercury.backend.global.common.ApiResponse;

import lombok.RequiredArgsConstructor;

/* [7.2] 말로 검색 API. 누구나 (SecurityConfig의 anyRequest().permitAll()에 들어가서 고칠 것 없음) */
@RestController
@RequiredArgsConstructor
public class AiSearchController {

    private final AiSearchService aiSearchService;

    /* API-AI-01 POST /api/ai/search-conditions { "sentence": "…" } → 조건만 (화면이 그 조건으로 LIB-01) */
    @PostMapping("/api/ai/search-conditions")
    public ApiResponse<AiSearchResponse> searchConditions(@RequestBody AiSearchRequest request) {
        return ApiResponse.ok(aiSearchService.search(request));
    }
}
