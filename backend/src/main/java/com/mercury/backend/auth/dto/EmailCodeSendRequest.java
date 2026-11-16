package com.mercury.backend.auth.dto;

import com.mercury.backend.auth.domain.VerificationPurpose;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/* API-AUTH-10 요청: { "email": "...", "purpose": "SIGNUP" } */
public record EmailCodeSendRequest(
        @NotBlank String email,
        @NotNull VerificationPurpose purpose) {
}