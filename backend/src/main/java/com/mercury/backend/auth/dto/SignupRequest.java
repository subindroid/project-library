package com.mercury.backend.auth.dto;

import com.mercury.backend.member.domain.AgeGroup;
import com.mercury.backend.member.domain.Gender;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/* API-AUTH-04 요청 (빈 칸이면 400 INVALID_INPUT + field) */
public record SignupRequest(
        @NotBlank String email,
        @NotBlank String password,
        @NotBlank String nickname,
        @NotNull Gender gender,
        @NotNull AgeGroup ageGroup,
        @NotNull @Valid Agreements agreements) {

    /* 약관 동의: age14·terms·privacy는 필수(true여야 함), push는 선택 */
    public record Agreements(boolean age14, boolean terms, boolean privacy, boolean push) {

        public boolean allRequiredAgreed() {
            return age14 && terms && privacy;
        }
    }
}