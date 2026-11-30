package com.mercury.backend.library.service;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.library.dto.HoursData;
import com.mercury.backend.library.dto.LibraryHoursRequest;

/*
 * [8.2] 관리자가 직접 넣는 운영시간 검사 (API-ADM-09, NFR-07 입력 검사)
 * DB·스프링 없이 글자만 보는 규칙이라 static (SearchConditionRule과 같은 방식) → 테스트가 쉬움
 *
 * 규칙
 *  - 요일 = MON~SUN, 같은 요일 두 번 X, 적어도 한 요일은 있어야 함
 *  - 한 요일 구간 1~3개 [제안: 점심시간 쉬는 곳이 2구간이라 넉넉히 3]
 *  - 시각 "HH:mm" (00:00 ~ 24:00). 여는 시각 < 닫는 시각, 자정 넘김 X (DB CHECK close_time > open_time)
 *  - 같은 요일 구간끼리 겹치면 X (다음 구간 여는 시각 >= 앞 구간 닫는 시각)
 *  - "24:00"은 23:59:59로 저장 (ERD 4-7)
 *  - 휴관 요일은 운영 요일과 겹치면 X
 *  - n번째 주 규칙 = "2,4:MON" 모양만 (OpenNowCalculator가 읽는 모양)
 */
public final class ManualHoursRule {

    static final List<String> DAY_CODES = List.of("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN");
    static final int MAX_PERIODS = 3;
    private static final Pattern TIME = Pattern.compile("^([01]\\d|2[0-3]):[0-5]\\d$|^24:00$");
    private static final Pattern NTH_RULE = Pattern.compile("^[1-5](,[1-5])*:(MON|TUE|WED|THU|FRI|SAT|SUN)$");
    private static final LocalTime END_OF_DAY = LocalTime.of(23, 59, 59);

    private ManualHoursRule() {
    }

    /* 요청 → library_hours 줄 목록 (요일 → 구간 순, period는 1부터). 틀리면 400 INVALID_INPUT */
    public static List<HoursData> toHours(List<LibraryHoursRequest.Day> days) {
        if (days == null || days.isEmpty()) {
            throw invalid("hours");
        }
        Set<String> seen = new HashSet<>();
        List<HoursData> result = new ArrayList<>();
        for (LibraryHoursRequest.Day d : days) {
            int weekday = weekday(d == null ? null : d.day(), "hours");
            if (!seen.add(d.day())) {
                throw invalid("hours");                                   // 같은 요일 두 번
            }
            List<LibraryHoursRequest.Period> periods = d.periods();
            if (periods == null || periods.isEmpty() || periods.size() > MAX_PERIODS) {
                throw invalid("hours");
            }
            List<LocalTime[]> slots = new ArrayList<>();
            for (LibraryHoursRequest.Period p : periods) {
                if (p == null || "24:00".equals(p.open())) {
                    throw invalid("hours");                               // 24:00에 여는 건 없음
                }
                LocalTime open = time(p.open());
                LocalTime close = time(p.close());
                if (!open.isBefore(close)) {
                    throw invalid("hours");                               // 여는 시각 < 닫는 시각
                }
                slots.add(new LocalTime[] { open, close });
            }
            slots.sort(Comparator.comparing(s -> s[0]));                  // 여는 시각 순으로
            for (int i = 1; i < slots.size(); i++) {
                if (slots.get(i)[0].isBefore(slots.get(i - 1)[1])) {
                    throw invalid("hours");                               // 구간이 겹침
                }
            }
            for (int i = 0; i < slots.size(); i++) {
                result.add(new HoursData(weekday, i + 1, slots.get(i)[0], slots.get(i)[1]));
            }
        }
        result.sort(Comparator.comparingInt(HoursData::weekday).thenComparingInt(HoursData::period));
        return result;
    }

    /* 휴관 요일 ["SUN","MON"] → "MON,SUN" (월~일 순, DB 글자 모양). 없으면 null. 운영 요일과 겹치면 400 */
    public static String closedWeekdays(List<String> closed, List<HoursData> hours) {
        if (closed == null || closed.isEmpty()) {
            return null;
        }
        Set<Integer> openDays = new HashSet<>();
        hours.forEach(h -> openDays.add(h.weekday()));
        Set<Integer> days = new HashSet<>();
        for (String c : closed) {
            int weekday = weekday(c, "closedWeekdays");
            if (!days.add(weekday) || openDays.contains(weekday)) {
                throw invalid("closedWeekdays");                          // 두 번 또는 운영 요일과 겹침
            }
        }
        return String.join(",", days.stream().sorted().map(w -> DAY_CODES.get(w - 1)).toList());
    }

    /* n번째 주 규칙: 빈 칸이면 null, 모양이 틀리면 400 */
    public static String nthRule(String rule) {
        if (rule == null || rule.isBlank()) {
            return null;
        }
        String r = rule.replace(" ", "");
        if (!NTH_RULE.matcher(r).matches()) {
            throw invalid("closedNthRule");
        }
        return r;
    }

    /* "MON" → 1 ... "SUN" → 7 */
    private static int weekday(String code, String field) {
        int i = code == null ? -1 : DAY_CODES.indexOf(code.strip());
        if (i < 0) {
            throw invalid(field);
        }
        return i + 1;
    }

    /* "09:00" → 09:00, "24:00" → 23:59:59 */
    private static LocalTime time(String s) {
        if (s == null || !TIME.matcher(s.strip()).matches()) {
            throw invalid("hours");
        }
        if (s.strip().equals("24:00")) {
            return END_OF_DAY;
        }
        return LocalTime.parse(s.strip());
    }

    private static BusinessException invalid(String field) {
        return new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", field));
    }
}
