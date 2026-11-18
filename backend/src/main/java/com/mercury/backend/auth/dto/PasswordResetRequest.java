package com.mercury.backend.auth.dto;

import jakarta.validation.constraints.NotBlank;

/* API-AUTH-12 새 비밀번호 저장 요청 (빈 칸이면 400 INVALID_INPUT + field) */
public record PasswordResetRequest(
        @NotBlank String email,
        @NotBlank String newPassword) {
}