package com.mercury.backend.auth.dto;

import jakarta.validation.constraints.NotBlank;

/* API-AUTH-05 요청 */
public record LoginRequest(
        @NotBlank String email,
        @NotBlank String password) {
}