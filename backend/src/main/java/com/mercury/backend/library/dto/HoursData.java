package com.mercury.backend.library.dto;

import java.time.LocalTime;

/* [5.2b] 운영 구간 한 줄 (library_hours 모양). weekday 1=월 ~ 7=일 */
public record HoursData(int weekday, int period, LocalTime openTime, LocalTime closeTime) {
}