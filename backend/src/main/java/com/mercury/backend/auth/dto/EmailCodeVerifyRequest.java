package com.mercury.backend.auth.dto;

import com.mercury.backend.auth.domain.VerificationPurpose;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/* API-AUTH-11 요청: { "email": "...", "purpose": "SIGNUP", "code": "482913" } */
public record EmailCodeVerifyRequest(
        @NotBlank String email,
        @NotNull VerificationPurpose purpose,
        @NotBlank @Pattern(regexp = "\\d{6}") String code) {   // 숫자 6개가 아니면 400 INVALID_INPUT {field: code}
}