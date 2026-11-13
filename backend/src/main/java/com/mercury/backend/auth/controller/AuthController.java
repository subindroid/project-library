package com.mercury.backend.auth.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.mercury.backend.auth.dto.CheckResult;
import com.mercury.backend.auth.service.EmailCheckService;
import com.mercury.backend.global.common.ApiResponse;
import com.mercury.backend.member.service.NicknameService;

import lombok.RequiredArgsConstructor;

/* 이메일 가입·로그인 API (API-AUTH). 로그아웃만 회원, 나머지는 누구나 */
@RestController
@RequiredArgsConstructor
public class AuthController {

    private final EmailCheckService emailCheckService;
    private final NicknameService nicknameService;

    /* API-AUTH-07 GET /api/auth/email-check?email=… */
    @GetMapping("/api/auth/email-check")
    public ApiResponse<CheckResult> checkEmail(@RequestParam String email) {
        return ApiResponse.ok(CheckResult.of(emailCheckService.check(email)));
    }

    /* API-AUTH-08 GET /api/auth/nickname-check?nickname=… (로그인했으면 내 닉네임은 AVAILABLE) */
    @GetMapping("/api/auth/nickname-check")
    public ApiResponse<CheckResult> checkNickname(@RequestParam String nickname,
            @AuthenticationPrincipal Long memberId) {
        return ApiResponse.ok(CheckResult.of(nicknameService.check(nickname, memberId)));
    }
}