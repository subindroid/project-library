package com.mercury.backend.event.domain;

/* [6.3] 진행 칩: 진행 중 = 시작일 ≤ 오늘 ≤ 끝나는 날 / 진행 예정 = 시작일 > 오늘 (API 목록 EVT-01) */
public enum EventStatus {
    ONGOING, UPCOMING
}