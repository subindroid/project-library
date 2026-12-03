package com.mercury.backend.genre.dto;

import java.util.List;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/*
 * [8.3] API-ADM-14 POST /api/admin/genres
 * 예) { "name": "만화", "sortOrder": 13, "kdcPrefixes": ["657"] }
 * sortOrder를 안 보내면 맨 뒤, kdcPrefixes를 안 보내면 연결 없음
 * 이름 20자 = genre.name VARCHAR(20)
 */
public record GenreCreateRequest(
        @NotBlank @Size(max = 20) String name,
        @Min(1) @Max(999) Integer sortOrder,        // 범위는 [제안]
        List<String> kdcPrefixes) {
}
