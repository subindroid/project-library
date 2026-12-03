package com.mercury.backend.admin.dto;

import java.time.OffsetDateTime;

import com.mercury.backend.global.config.TimeConfig;
import com.mercury.backend.notification.domain.Notice;

/*
 * [8.3] 관리자 공지 한 줄 (API-ADM-15 목록·상세·작성·수정 응답 모두 이 모양)
 * 공지는 몇십 개뿐이라 목록에도 본문(content)을 넣어요 → A5 화면이 목록에서 바로 고치기 창을 열 수 있게 [제안]
 */
public record AdminNoticeResponse(
        Long id,
        String title,
        String content,
        boolean visible,
        Long createdBy,              // 쓴 관리자 번호
        Long updatedBy,              // 마지막으로 고친 관리자 번호 (안 고쳤으면 null)
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt) {

    public static AdminNoticeResponse from(Notice n) {
        return new AdminNoticeResponse(n.getId(), n.getTitle(), n.getContent(), n.isVisible(),
                n.getCreatedBy(), n.getUpdatedBy(),
                AdminSyncLogResponse.seoul(n.getCreatedAt()), AdminSyncLogResponse.seoul(n.getUpdatedAt()));
    }
}
