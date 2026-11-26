package com.mercury.backend.ai.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.mercury.backend.ai.dto.AiRecommendRequest;
import com.mercury.backend.ai.dto.AiRecommendResponse;
import com.mercury.backend.ai.service.AiRecommendService;
import com.mercury.backend.global.common.ApiResponse;

import lombok.RequiredArgsConstructor;

/* [7.1] AI 추천 API. 회원만 (비로그인 401 LOGIN_REQUIRED = 서비스에서) */
@RestController
@RequiredArgsConstructor
public class AiRecommendController {

    private final AiRecommendService aiRecommendService;

    /* API-AI-02 POST /api/ai/recommendations (10~50초 걸릴 수 있어요. 기다림 안내는 화면 타이머) */
    @PostMapping("/api/ai/recommendations")
    public ApiResponse<AiRecommendResponse> recommend(@AuthenticationPrincipal Long memberId,
            @RequestBody AiRecommendRequest request) {
        return ApiResponse.ok(aiRecommendService.recommend(memberId, request));
    }
}
