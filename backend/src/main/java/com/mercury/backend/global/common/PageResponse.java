package com.mercury.backend.global.common;

import java.util.List;

import org.springframework.data.domain.Page;

/**
 * 페이지가 있는 목록의 data 모양 (API 목록 0-2, 0-3)
 * { "items": [...], "page": 0, "size": 20, "totalCount": 132 }
 */
public record PageResponse<T>(List<T> items, int page, int size, long totalCount) {

    /** JPA가 돌려준 Page를 우리 모양으로. 예) return ApiResponse.ok(PageResponse.of(libraryPage)); */
    public static <T> PageResponse<T> of(Page<T> page) {
        return new PageResponse<>(page.getContent(), page.getNumber(), page.getSize(), page.getTotalElements());
    }
}
