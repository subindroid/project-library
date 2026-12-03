package com.mercury.backend.readinglog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/*
 * [8.3] API-ADM-21 POST /api/admin/forbidden-words { "word": "바보" }
 * 50자 = forbidden_word.word VARCHAR(50). 공백을 빼고 영어는 소문자로 바꿔서 저장해요(서비스)
 */
public record ForbiddenWordRequest(@NotBlank @Size(max = 50) String word) {
}
