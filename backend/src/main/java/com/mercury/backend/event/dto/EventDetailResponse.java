package com.mercury.backend.event.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.mercury.backend.event.domain.Event;
import com.mercury.backend.event.domain.EventKind;
import com.mercury.backend.event.domain.TargetGroup;
import com.mercury.backend.library.domain.Library;

/*
 * [6.3] API-EVT-02 행사 상세 = 목록 한 줄 칸 + 아래 칸 (API 목록 2-4)
 * - programText: 행사 안내(없으면 null)
 * - feeText: 유료일 때만 요금 문구. 무료·빈칸이면 null
 * - targetText: 대상 원문 (없으면 null → 화면 "누구나")
 * - linkUrl: 수집이 이미 ORG_LINK, 없으면 HMPG_ADDR로 골라 저장해 둠(규칙 E12)
 * - lat·lng: 연결된 도서관 좌표 (지도·길찾기). 연결 안 됐으면 행사 좌표 [제안]
 */
public record EventDetailResponse(
        Long id,
        String title,
        EventKind kind,
        LocalDate startDate,
        LocalDate endDate,
        String timeText,
        Long libraryId,
        String libraryName,
        String place,
        TargetGroup targetGroup,
        Boolean free,
        String category,
        String imageUrl,
        String programText,
        String feeText,
        String targetText,
        String linkUrl,
        BigDecimal lat,
        BigDecimal lng) {

    public static EventDetailResponse from(Event e) {
        Library library = EventItemResponse.visibleLibrary(e);
        BigDecimal lat = library != null ? library.getLat() : e.getLat();
        BigDecimal lng = library != null ? library.getLng() : e.getLng();
        String feeText = Boolean.FALSE.equals(e.getFree()) ? e.getFeeRaw() : null;
        return new EventDetailResponse(e.getId(), e.getTitle(), e.kind(), e.getStartDate(), e.getEndDate(),
                e.getTimeRaw(), library == null ? null : library.getId(), library == null ? null : library.getName(),
                e.getPlaceRaw(), e.effectiveTargetGroup(), e.getFree(), e.getCategory(), e.getImageUrl(),
                e.getProgramText(), feeText, e.getTarget(), e.getLinkUrl(), lat, lng);
    }
}