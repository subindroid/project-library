package com.mercury.backend.admin.dto;

import java.time.OffsetDateTime;
import java.util.List;

import com.mercury.backend.genre.domain.Genre;
import com.mercury.backend.genre.dto.GenreAdminView;

/*
 * [8.3] 관리자 장르 한 개 (API-ADM-14 목록·추가·수정 응답)
 * { id, name, sortOrder, kdcPrefixes: ["813","823"], keywordCount: 6, updatedBy, updatedAt }
 * keywordCount가 0이면 화면에 "칩 없음, 마법사에서 고르면 다음 단계가 비어요" 같은 표시를 하면 좋아요
 */
public record AdminGenreResponse(
        Integer id,
        String name,
        int sortOrder,
        List<String> kdcPrefixes,
        int keywordCount,
        Long updatedBy,               // seed로 넣은 장르는 null
        OffsetDateTime updatedAt) {

    public static AdminGenreResponse from(GenreAdminView v) {
        Genre g = v.genre();
        return new AdminGenreResponse(g.getId(), g.getName(), g.getSortOrder(), v.kdcPrefixes(), v.keywordCount(),
                g.getUpdatedBy(), AdminSyncLogResponse.seoul(g.getUpdatedAt()));
    }
}
