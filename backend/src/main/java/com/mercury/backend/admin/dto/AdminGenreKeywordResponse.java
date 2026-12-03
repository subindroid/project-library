package com.mercury.backend.admin.dto;

import java.time.OffsetDateTime;

import com.mercury.backend.genre.domain.GenreKeyword;

/* [8.3] 키워드 칩 한 개 (API-ADM-22 목록·추가·수정 응답) { id, genreId, keyword, sortOrder, updatedBy, updatedAt } */
public record AdminGenreKeywordResponse(
        Integer id,
        Integer genreId,
        String keyword,
        int sortOrder,
        Long updatedBy,
        OffsetDateTime updatedAt) {

    public static AdminGenreKeywordResponse from(GenreKeyword k) {
        return new AdminGenreKeywordResponse(k.getId(), k.getGenreId(), k.getKeyword(), k.getSortOrder(),
                k.getUpdatedBy(), AdminSyncLogResponse.seoul(k.getUpdatedAt()));
    }
}
