package com.mercury.backend.genre.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/*
 * [8.3] API-ADM-22 POST /api/admin/genres/{id}/keywords { "keyword": "우주", "sortOrder": 7 }
 * 30자 = genre_keyword.keyword VARCHAR(30). sortOrder를 안 보내면 그 장르 맨 뒤
 */
public record KeywordCreateRequest(
        @NotBlank @Size(max = 30) String keyword,
        @Min(1) @Max(999) Integer sortOrder) {
}
