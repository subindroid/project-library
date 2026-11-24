package com.mercury.backend.event.domain;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/*
 * [6.3] 행사 구분 칩 [행사]/[프로그램] (API 목록 0-3, 11/4 확정: 이름 예외 PROGRAM은 이 코드 값으로만)
 * DB 칸이 아니라 기간으로 계산: 시작일~끝나는 날이 14일 이하면 EVENT, 15일 이상이면 PROGRAM
*/
public enum EventKind {
    EVENT, PROGRAM;

    static final int EVENT_MAX_DAYS = 14; // 14일보다 길면 프로그램, 짧으면 행사

    /* 시작일·끝나는 날을 둘 다 셈 (11/1~11/1 = 1일, 11/1~11/14 = 14일 → EVENT) [제안] */
    public static EventKind of(LocalDate start, LocalDate end) {
        long days = ChronoUnit.DAYS.between(start, end) + 1;
        return days <= EVENT_MAX_DAYS ? EVENT : PROGRAM;
    }
}