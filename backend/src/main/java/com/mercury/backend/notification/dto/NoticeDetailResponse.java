package com.mercury.backend.notification.dto;

import java.time.OffsetDateTime;

import com.mercury.backend.global.config.TimeConfig;
import com.mercury.backend.notification.domain.Notice;

/* [8.3] COMMON-05 상세 { id, title, content, createdAt } (승은 mock 모양 그대로) */
public record NoticeDetailResponse(Long id, String title, String content, OffsetDateTime createdAt) {

    public static NoticeDetailResponse from(Notice n) {
        return new NoticeDetailResponse(n.getId(), n.getTitle(), n.getContent(),
                n.getCreatedAt().atZone(TimeConfig.SEOUL).toOffsetDateTime());
    }
}
