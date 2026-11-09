package com.mercury.backend.sync.rule;

import java.time.LocalTime;

/*
 * 운영시간 한 칸 = library_hours 한 줄 (ERD v8 4-7)
 * weekday: 1=월 ~ 7=일 (자바 DayOfWeek.getValue()와 같은 번호)
 * period : 그날 몇 번째 구간 (점심시간이 있으면 1, 2)
 * 24:00과 자정 넘김의 끝은 23:59:59로 담아요 (LocalTime은 24:00을 못 담음)
 */
public record HoursSlot(int weekday, int period, LocalTime openTime, LocalTime closeTime) {
}
