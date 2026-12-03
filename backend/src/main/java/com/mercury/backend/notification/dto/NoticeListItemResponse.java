package com.mercury.backend.notification.dto;

import java.time.OffsetDateTime;

import com.mercury.backend.global.config.TimeConfig;
import com.mercury.backend.notification.domain.Notice;

/*
 * [8.3] COMMON-05 목록 한 줄 { id, title, createdAt } (본문 없음)
 * 모양은 승은 frontend/src/mocks/notices.js 그대로 → 승은은 noticeApi.js의 TODO 두 줄만 바꾸면 돼요
 */
public record NoticeListItemResponse(Long id, String title, OffsetDateTime createdAt) {

    public static NoticeListItemResponse from(Notice n) {
        return new NoticeListItemResponse(n.getId(), n.getTitle(),
                n.getCreatedAt().atZone(TimeConfig.SEOUL).toOffsetDateTime());   // "2026-12-03T10:00:00+09:00"
    }
}
