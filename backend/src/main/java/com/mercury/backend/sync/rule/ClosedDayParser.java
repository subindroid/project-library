package com.mercury.backend.sync.rule;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

/*
 * 휴관일 원문 → closed_weekdays / closed_on_holiday / closed_nth_rule (데이터 점검 규칙 v6 3장 R8, WBS 5.3)
 */
@Component
public class ClosedDayParser {

    static final List<String> WEEKDAY_CODES = List.of("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN");

    private static final Pattern DATE = Pattern.compile("\\d{1,2}월\\d{1,2}일");                 // 8월12일
    private static final Pattern NTH_NUMBER = Pattern.compile("(\\d)[,·](\\d)주");               // 1,3주
    private static final Pattern NTH_WORD = Pattern.compile("(첫|둘|셋|넷)째[/,]?(첫|둘|셋|넷)째"); // 둘째,넷째
    private static final Pattern DAY_CHAR = Pattern.compile("[월화수목금토일]");
    // 요일 글자(월·일)가 들어 있지만 요일이 아닌 말: 매월, 창립기념일, 임시휴관일, 명절 당일
    private static final Pattern NOT_A_DAY = Pattern.compile("매월|[가-힣]*기념일|[가-힣]*휴관일|당일");
    private static final Map<String, String> NTH_TO_NUMBER = Map.of("첫", "1", "둘", "2", "셋", "3", "넷", "4");

    public ClosedDayResult parse(String raw) {
        if (raw == null) {
            return new ClosedDayResult(false, "빈 값", null, null, null);
        }
        String s = raw.strip().replace(" ", "").replace("·", ",");
        s = DATE.matcher(s).replaceAll("");                          // R8-8 날짜는 지움
        s = s.replace("첫번째", "첫째").replace("두번째", "둘째")
                .replace("세번째", "셋째").replace("네번째", "넷째");

        if (s.isEmpty() || s.equals("없음") || s.equals("-")) {
            return new ClosedDayResult(false, "빈 값", null, null, null);               // R8-7
        }
        if (s.contains("휴관중")) {
            return new ClosedDayResult(false, "휴관중", null, null, null);              // R6에서 처리
        }
        if (s.contains("연중무휴")) {
            return new ClosedDayResult(true, "OK", "", false, null);                    // R8-6
        }
        Boolean holiday = (s.contains("공휴일") || s.contains("휴일")) ? Boolean.TRUE : null;   // R8-3

        Matcher m = NTH_NUMBER.matcher(s);
        if (!m.find()) {
            m = NTH_WORD.matcher(s);
            if (!m.find()) {
                m = null;
            }
        }
        if (m != null) {                                                                // R8-5 n번째 주
            String a = NTH_TO_NUMBER.getOrDefault(m.group(1), m.group(1));
            String b = NTH_TO_NUMBER.getOrDefault(m.group(2), m.group(2));
            Matcher day = DAY_CHAR.matcher(s.substring(m.end()));
            if (!day.find()) {
                return new ClosedDayResult(false, "n주 요일 없음", null, holiday, null);
            }
            String code = WEEKDAY_CODES.get(HoursParser.DAY_CHARS.indexOf(day.group()));
            return new ClosedDayResult(true, "OK", "", holiday, a + "," + b + ":" + code);
        }
        if (s.contains("이외") || s.contains("만운영") || s.contains("마지막")) {          // [11/9] "마지막주 일요일"은 표현할 형식이 없음
            return new ClosedDayResult(false, "해석 불가", null, holiday, null);
        }

        String t = s.replaceAll("(법정|임시|관공서)?공휴일|휴일", "");
        t = t.replaceAll("일요일을?제외한?|일요일제외", "");                            // R8-4
        t = NOT_A_DAY.matcher(t).replaceAll("");                                       // 요일 아닌 말 먼저 지움
        t = t.replace("요일", "");
        t = t.replace("주말", "토일");                                                  // R8-2
        t = t.replace("평일", "월화수목금");                                            // [11/12] 430 "평일, 토요일": '평일'의 '일'을 일요일로 읽던 버그
        Set<Integer> days = new TreeSet<>();
        Matcher d = DAY_CHAR.matcher(t);
        while (d.find()) {
            days.add(HoursParser.DAY_CHARS.indexOf(d.group()) + 1);
        }
        String weekdays = days.stream().map(n -> WEEKDAY_CODES.get(n - 1)).collect(Collectors.joining(","));
        return new ClosedDayResult(true, "OK", weekdays, holiday, null);               // R8-1
    }
}
