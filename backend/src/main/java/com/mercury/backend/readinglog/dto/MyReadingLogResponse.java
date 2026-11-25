package com.mercury.backend.readinglog.dto;

import java.time.OffsetDateTime;

import com.mercury.backend.global.config.TimeConfig;
import com.mercury.backend.readinglog.domain.ReadingLog;

/* [6.5] 책 상세의 myReadingLog: 내 기록 (읽은 날짜 = createdAt의 날짜) */
public record MyReadingLogResponse(Long id, int rating, String review, OffsetDateTime createdAt) {

    public static MyReadingLogResponse from(ReadingLog log) {
        return new MyReadingLogResponse(log.getId(), log.getRating(), log.getReview(),
                log.getCreatedAt().atZone(TimeConfig.SEOUL).toOffsetDateTime());
    }
}
