package com.mercury.backend.event.dto;

import java.time.LocalDate;
import java.util.List;

/*
 * [7.5] NOTI-01: 한 도서관의 새 행사 묶음 (같은 도서관 행사가 여러 개면 알림 하나로, NOTI-01 ③)
 * events는 시작일 빠른 순
 */
public record NewEventGroup(Long libraryId, String libraryName, List<Item> events) {

    public record Item(Long id, String title, LocalDate startDate) {
    }
}
