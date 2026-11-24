package com.mercury.backend.event.domain;

/* [6.3] 요금 칩: 무료(free = TRUE) / 유료(free = FALSE). 요금 빈칸(NULL)은 어느 쪽에도 안 나옴 (API 목록 EVT-01) */
public enum FeeFilter {
    FREE, PAID
}