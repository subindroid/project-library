package com.mercury.backend.auth.dto;

import com.mercury.backend.member.domain.AgeGroup;
import com.mercury.backend.member.domain.Gender;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/*
 * API-AUTH-03 카카오 가입 마무리 요청 = AUTH-04에서 email·password를 뺀 것 (API v2)
 * 카카오 회원번호는 여기서 안 받음 → 세션의 가입 대기(KakaoSession)에서 꺼냄
 * 약관 모양은 이메일 가입과 같은 SignupRequest.Agreements를 그대로 씀
 */
public record KakaoSignupRequest(
        @NotBlank String nickname,
        @NotNull Gender gender,
        @NotNull AgeGroup ageGroup,
        @NotNull @Valid SignupRequest.Agreements agreements) {
}