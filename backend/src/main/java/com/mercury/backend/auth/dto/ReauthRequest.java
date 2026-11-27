package com.mercury.backend.auth.dto;

import jakarta.validation.constraints.NotBlank;

/* [6.7] API-AUTH-09 요청 (이메일 회원). 카카오 회원은 이 API 대신 /api/auth/kakao/login?purpose=reauth */
public record ReauthRequest(
        @NotBlank String password) {
}