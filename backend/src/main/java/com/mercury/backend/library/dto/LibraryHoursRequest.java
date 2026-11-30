package com.mercury.backend.library.dto;

import java.util.List;

import jakarta.validation.constraints.NotNull;

/*
 * [8.2] API-ADM-09 PUT /api/admin/libraries/{id}/hours 요청 (API 초안 2장 예시와 같은 모양)
 * {
 *   "hours": [ { "day": "MON", "periods": [ { "open": "09:00", "close": "12:00" },
 *                                            { "open": "13:00", "close": "18:00" } ] },
 *              { "day": "WED", "periods": [ { "open": "09:00", "close": "24:00" } ] } ],
 *   "closedWeekdays": ["SUN"], "closedOnHoliday": true, "closedNthRule": "2,4:MON"
 * }
 * PUT = 통째로 바꾸기: 안 보낸 요일은 운영 구간이 없어져요. 검사 규칙은 ManualHoursRule
 */
public record LibraryHoursRequest(
        @NotNull List<Day> hours,
        List<String> closedWeekdays,   // 없으면 []
        Boolean closedOnHoliday,       // 모르면 null
        String closedNthRule) {        // 없으면 null

    public record Day(String day, List<Period> periods) {}

    public record Period(String open, String close) {}
}
