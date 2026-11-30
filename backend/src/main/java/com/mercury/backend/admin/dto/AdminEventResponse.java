package com.mercury.backend.admin.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;

import com.mercury.backend.event.domain.Event;
import com.mercury.backend.event.domain.MatchStatus;
import com.mercury.backend.event.domain.TargetGroup;
import com.mercury.backend.global.config.TimeConfig;

/*
 * [8.2] 관리자 행사 한 줄 (API-ADM-12 목록, ADM-13 보정 결과)
 * targetGroup = 관리자가 고친 값(없으면 null), effectiveTargetGroup = 화면에 실제로 쓰는 값(규칙 계산 포함)
 * manualOverride = true면 수집이 이 행사를 안 덮어씀
 */
public record AdminEventResponse(
        Long id,
        String title,
        Long libraryId,
        String libraryName,
        MatchStatus matchStatus,
        String placeRaw,
        LocalDate startDate,
        LocalDate endDate,
        String timeText,
        String target,                  // 대상 원문
        TargetGroup targetGroup,
        TargetGroup effectiveTargetGroup,
        Boolean free,                   // null = 요금 확인 필요
        String feeRaw,
        String category,
        String linkUrl,
        boolean hidden,
        boolean manualOverride,
        OffsetDateTime updatedAt,
        Long updatedBy) {

    public static AdminEventResponse from(Event e) {
        return new AdminEventResponse(e.getId(), e.getTitle(),
                e.getLibrary() == null ? null : e.getLibrary().getId(),
                e.getLibrary() == null ? null : e.getLibrary().getName(),
                e.getMatchStatus(), e.getPlaceRaw(), e.getStartDate(), e.getEndDate(), e.getTimeRaw(),
                e.getTarget(), e.getTargetGroup(), e.effectiveTargetGroup(), e.getFree(), e.getFeeRaw(),
                e.getCategory(), e.getLinkUrl(), e.isHidden(), e.isManualOverride(), seoul(e.getUpdatedAt()),
                e.getUpdatedBy());
    }

    private static OffsetDateTime seoul(LocalDateTime t) {
        return t == null ? null : t.atZone(TimeConfig.SEOUL).toOffsetDateTime();
    }
}
