package com.mercury.backend.sync.rule;

/*
 * 휴관일 파싱 결과 (데이터 점검 규칙 3장 R8)
 * ok              : 해석 성공 여부. 실패해도 원문(closed_raw)은 따로 저장해요
 * memo            : "OK" / "빈 값" / "휴관중" / "해석 불가" / "n주 요일 없음"
 * closedWeekdays  : "MON", "SAT,SUN". 매주 쉬는 요일이 없으면 "", 모르면 null
 * closedOnHoliday : 공휴일 휴관이면 true, 연중무휴면 false, 모르면 null
 * closedNthRule   : "2,4:MON" (매월 2·4번째 월요일), 없으면 null
 */
public record ClosedDayResult(boolean ok, String memo, String closedWeekdays,
                              Boolean closedOnHoliday, String closedNthRule) {
}
