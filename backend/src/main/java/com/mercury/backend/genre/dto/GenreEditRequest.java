package com.mercury.backend.genre.dto;

import java.util.List;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/*
 * [8.3] API-ADM-14 PATCH /api/admin/genres/{id}: 보낸 칸만 (null = 그대로)
 * 예) 이름만 { "name": "SF·판타지" } / 순서만 { "sortOrder": 2 }
 *     KDC 통째로 바꾸기 { "kdcPrefixes": ["813", "823"] } / KDC 연결 다 풀기 { "kdcPrefixes": [] }
 */
public record GenreEditRequest(
        @Size(max = 20) String name,
        @Min(1) @Max(999) Integer sortOrder,
        List<String> kdcPrefixes) {

    public boolean isEmpty() {
        return name == null && sortOrder == null && kdcPrefixes == null;
    }
}
