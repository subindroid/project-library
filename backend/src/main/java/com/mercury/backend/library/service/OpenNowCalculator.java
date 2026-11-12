package com.mercury.backend.library.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import org.springframework.stereotype.Component;

import com.mercury.backend.library.domain.Library;
import com.mercury.backend.library.domain.LibraryHours;
import com.mercury.backend.library.domain.LibraryStatus;

/*
 * "지금 운영 중인가" 계산 (ERD v9 4-7 아래 설명, 데이터 점검 규칙 3-2, LIB-01 ④)
 *
 * 돌려주는 값
 *   TRUE  = 열려 있음
 *   FALSE = 닫혀 있음
 *   null  = 알 수 없음 (운영시간을 못 읽은 도서관. 열림/닫힘을 단정하지 않음)
 *
 * 순서
 *   1) 휴관중(CLOSED_TEMP)이면 무조건 닫힘
 *   2) 운영시간 파싱 실패면 모름(null)
 *   3) 오늘이 공휴일이고 그 도서관이 공휴일 휴관(closed_on_holiday = TRUE)이면 닫힘
 *   4) 오늘이 n번째 주 휴관(closed_nth_rule "2,4:MON")에 걸리면 닫힘
 *   5) 오늘 요일의 운영 구간 중 지금 시각이 들어가는 게 있으면 열림
 *   매주 쉬는 요일(closed_weekdays)은 운영 구간 표(library_hours)에서 이미 빠져 있어서 따로 안 봄 (5.3 파서 removeClosedDays)
 */
@Component
public class OpenNowCalculator {

    private static final LocalTime END_OF_DAY = LocalTime.of(23, 59, 59);   // 24:00 마감은 23:59:59로 저장돼 있음 (ERD 4-7)
    private static final List<String> WEEKDAY_CODES = List.of("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN");

    /* 도서관 엔티티로 부를 때 (서비스에서 씀) */
    public Boolean isOpen(Library library, List<LibraryHours> hours, LocalDateTime now, boolean isHoliday) {
        return isOpen(library.getStatus(), library.isHoursParseOk(), library.getClosedOnHoliday(),
                library.getClosedNthRule(), hours, now, isHoliday);
    }

    /** 
     * 실제 계산. 테스트에서 도서관 엔티티 없이 값만 넣어 볼 수 있게 따로 둠
     * @param hours     그 도서관의 운영 구간 전부 (library_hours)
     * @param now       지금 (서울 시각)
     * @param isHoliday 오늘이 공휴일인지 (holiday 테이블)
     */
    public Boolean isOpen(LibraryStatus status, boolean hoursParseOk, Boolean closedOnHoliday, String closedNthRule,
            List<LibraryHours> hours, LocalDateTime now, boolean isHoliday) {
        if (status != LibraryStatus.OPEN) {
            return false;                                               // 1) 휴관중
        }
        if (!hoursParseOk) {
            return null;                                                // 2) 모름
        }
        if (isHoliday && Boolean.TRUE.equals(closedOnHoliday)) {
            return false;                                               // 3) 공휴일 휴관
        }
        if (isNthWeekClosed(closedNthRule, now.toLocalDate())) {
            return false;                                               // 4) n번째 주 휴관
        }
        int today = now.getDayOfWeek().getValue();                      // 1=월 ~ 7=일 (library_hours.weekday와 같은 번호)
        LocalTime time = now.toLocalTime();
        for (LibraryHours h : hours) {
            if (h.getWeekday() == today && isInside(time, h.getOpenTime(), h.getCloseTime())) {
                return true;                                            // 5) 지금 열려 있는 구간이 있음
            }
        }
        return false;
    }

    /* open <= 지금 < close. 단 23:59:59 마감(=24:00)은 23:59:59 그 순간까지 열림으로 봄 */
    static boolean isInside(LocalTime time, LocalTime open, LocalTime close) {
        if (time.isBefore(open)) {
            return false;
        }
        return close.equals(END_OF_DAY) || time.isBefore(close);
    }

    /*
     * "2,4:MON" = 매월 둘째·넷째 월요일 휴관.
     * 그 달의 몇 번째 월요일인지 = (날짜 - 1) / 7 + 1  예) 11월 9일(월) → 2번째, 11월 30일 → 5번째
     * 형식이 이상하면 휴관 아님으로 봄 (값은 5.3 파서만 만들어서 형식이 정해져 있음)
     */
    static boolean isNthWeekClosed(String rule, LocalDate date) {
        if (rule == null || rule.isBlank()) {
            return false;
        }
        String[] parts = rule.split(":");                               // ["2,4", "MON"]
        if (parts.length != 2) { // 모양이 이상해서 못 읽은 것 -> false
            return false;
        }
        int ruleDay = WEEKDAY_CODES.indexOf(parts[1].strip()) + 1;       // "MON" → 1
        if (ruleDay != date.getDayOfWeek().getValue()) { // getDayOfWeek() -> 날짜로 요일 구함
            return false;                                               // 오늘이 그 요일이 아님
        }
        String nth = String.valueOf((date.getDayOfMonth() - 1) / 7 + 1); // 오늘이 이 달의 몇 번째 그 요일인지
        // getDayOfMonth() -> 해당 월의 몇 번째 날(일자)을 int 로 반환. 
        for (String n : parts[0].split(",")) {
            if (n.strip().equals(nth)) {
                return true;
            }
        }
        return false;
    }
}