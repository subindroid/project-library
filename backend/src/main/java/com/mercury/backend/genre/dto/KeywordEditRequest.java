package com.mercury.backend.genre.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/* [8.3] API-ADM-22 PATCH /api/admin/genre-keywords/{id}: 보낸 칸만 { "keyword": "우주 탐험" } / { "sortOrder": 1 } */
public record KeywordEditRequest(
        @Size(max = 30) String keyword,
        @Min(1) @Max(999) Integer sortOrder) {

    public boolean isEmpty() {
        return keyword == null && sortOrder == null;
    }
}
