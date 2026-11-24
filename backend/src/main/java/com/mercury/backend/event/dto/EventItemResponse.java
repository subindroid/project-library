package com.mercury.backend.event.dto;

import java.time.LocalDate;

import com.mercury.backend.event.domain.Event;
import com.mercury.backend.event.domain.EventKind;
import com.mercury.backend.event.domain.TargetGroup;
import com.mercury.backend.library.domain.Library;

/*
 * [6.3] 행사 목록 한 줄 (API-EVT-01 items, 승은 mocks events.js와 같은 칸)
 * - 도서관에 연결 안 됐거나 그 도서관이 숨김이면 libraryId·libraryName = null, place(장소 원문)만 [제안: 숨김 도서관]
 * - timeText = 시간 원문(time_raw) 그대로
 */
public record EventItemResponse(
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
        Boolean free,               // null = 요금 확인 필요
        String category,
        String imageUrl) {

    public static EventItemResponse from(Event e) {
        Library library = visibleLibrary(e);
        return new EventItemResponse(e.getId(), e.getTitle(), e.kind(), e.getStartDate(), e.getEndDate(),
                e.getTimeRaw(), library == null ? null : library.getId(), library == null ? null : library.getName(),
                e.getPlaceRaw(), e.effectiveTargetGroup(), e.getFree(), e.getCategory(), e.getImageUrl());
    }

    /* 연결된 도서관이 있고 숨김이 아니면 그 도서관, 아니면 null */
    static Library visibleLibrary(Event e) {
        Library library = e.getLibrary();
        return library != null && library.isActive() ? library : null;
    }
}