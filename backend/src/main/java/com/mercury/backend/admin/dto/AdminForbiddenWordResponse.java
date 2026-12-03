package com.mercury.backend.admin.dto;

import java.time.OffsetDateTime;

import com.mercury.backend.readinglog.domain.ForbiddenWord;

/* [8.3] 금칙어 한 줄 (API-ADM-21 목록·추가 응답) { id, word, createdBy, createdAt } */
public record AdminForbiddenWordResponse(Integer id, String word, Long createdBy, OffsetDateTime createdAt) {

    public static AdminForbiddenWordResponse from(ForbiddenWord w) {
        return new AdminForbiddenWordResponse(w.getId(), w.getWord(), w.getCreatedBy(),   // createdBy: 처음 목록(seed)은 null
                AdminSyncLogResponse.seoul(w.getCreatedAt()));
    }
}
