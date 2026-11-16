package com.mercury.backend.member.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mercury.backend.global.common.ApiResponse;
import com.mercury.backend.member.dto.MeResponse;
import com.mercury.backend.member.service.MeService;

import lombok.RequiredArgsConstructor;

/* 내 정보 API (API-ME) */
@RestController
@RequiredArgsConstructor
public class MeController {

    private final MeService meService;

    /*
     * API-ME-01 GET /api/me
     * @AuthenticationPrincipal: 세션에 저장한 표의 주인(회원 번호)을 꺼내 줌. 비로그인이면 null
     */
    @GetMapping("/api/me")
    public ApiResponse<MeResponse> me(@AuthenticationPrincipal Long memberId) {
        return ApiResponse.ok(meService.getMe(memberId));
    }
}