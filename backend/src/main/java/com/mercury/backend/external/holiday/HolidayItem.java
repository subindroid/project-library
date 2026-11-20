package com.mercury.backend.external.holiday;

/*
 * 특일 정보 getRestDeInfo 한 줄 (docs/data-samples/holiday/getRestDeInfo_2026.json)
 * locdate는 숫자 20260101로 와요 → 여기서는 글자로 받아 두고, 날짜로 바꾸는 건 sync 쪽(H3)
 */
public record HolidayItem(String locdate, String dateName, String isHoliday) {
}