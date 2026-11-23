package com.mercury.backend.event.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

/*
 * 수집이 덮어쓰는 칸 묶음 (E8: 이것 말고는 안 바꿈). record라 equals로 "바뀌었나"를 한 번에 비교
 * 좌표는 BigDecimal이라 scale(소수 자리 수)까지 같아야 같다고 봐요 → 점검 규칙이 늘 7자리로 맞춰서 넘겨요
 */
public record EventValues(String title, String placeRaw, BigDecimal lat, BigDecimal lng, LocalDate startDate,
        LocalDate endDate, String timeRaw, String target, Boolean free, String feeRaw, String category,
        String programText, String linkUrl, String imageUrl) {
}