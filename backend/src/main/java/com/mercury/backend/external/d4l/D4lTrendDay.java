package com.mercury.backend.external.d4l;

import java.time.LocalDate;
import java.util.List;

/* 급상승 하루치: 응답의 date + 그날 책(최대 5권). 오늘 날짜는 비어서 올 때가 많아요 */
public record D4lTrendDay(LocalDate date, List<D4lTrendDoc> docs) {
}