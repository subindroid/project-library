package com.mercury.backend.ai.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.mercury.backend.ai.dto.AiBookSearchRequest;
import com.mercury.backend.ai.dto.AiBookSearchResponse;
import com.mercury.backend.ai.service.AiBookSearchService;
import com.mercury.backend.global.common.ApiResponse;

import lombok.RequiredArgsConstructor;

/* [7.3] AI 책찾기 API. 회원만 (비로그인 401 LOGIN_REQUIRED = 서비스에서, AI-02와 같음) */
@RestController
@RequiredArgsConstructor
public class AiBookSearchController {

    private final AiBookSearchService aiBookSearchService;

    /* API-AI-04 POST /api/ai/book-search { "mode": "PLOT" | "QUOTE", "text": "…" } (줄거리 최대 약 40초, 구절 약 30초) */
    @PostMapping("/api/ai/book-search")
    public ApiResponse<AiBookSearchResponse> bookSearch(@AuthenticationPrincipal Long memberId,
            @RequestBody AiBookSearchRequest request) {
        return ApiResponse.ok(aiBookSearchService.search(memberId, request));
    }
}
