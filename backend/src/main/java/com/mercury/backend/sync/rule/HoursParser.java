package com.mercury.backend.sync.rule;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

// 테스트 방법: cd \backend -> .\mvnw.cmd test "-Dtest=HoursParserTest"
/*
 * 운영시간 원문 → 요일별 구간 (데이터 점검 규칙 v6 2장 R7, WBS 5.3)
 * 모르는 형식은 억지로 읽지 않고 실패로 돌려줌 → hours_parse_ok = FALSE, 관리자가 직접 입력.
 */
@Component
public class HoursParser {

    static final String DAY_CHARS = "월화수목금토일"; // 1 = 월 ~ 7 = 일
    private static final int END_OF_DAY = 24 * 60; // 24:00을 분으로 = 1440

    // [시간 구간 글자 모양] "09:00~18:00", "18:00~익일 01:00"
    // 괄호 번호: (1)여는 시 (2)여는 분 (3)"익일"(있으면 다음 날까지) (4)닫는 시 (5)닫는 분
    // Pattern이 아니라 String인 이유: 아래 RANGE, LUNCH 두 곳에서 조각으로 다시 쓰려고
    private static final String TIME_RANGE = "(\\d{1,2}):(\\d{2})~(익일\\s*)?(\\d{1,2}):(\\d{2})";
    private static final Pattern RANGE = Pattern.compile(TIME_RANGE); // 시간 구간 찾기
    private static final Pattern LUNCH = Pattern.compile("\\(?점심(시간)?\\s*:?\\s*" + TIME_RANGE + "[^)]*\\)?"); // 점심 시간

    // [구간 뒤 괄호 속 요일] "10:00~14:00(토)", "09:00~17:00(토, 일)"
    private static final Pattern DAY_AFTER_RANGE = Pattern.compile("\\s*\\(\\s*([월화수목금토일,\\s]+)\\)");

    private static final Pattern NTH_WEEK = Pattern.compile("\\d,\\d주"); // n번째 주 운영

    // [괄호 안 예외 시간] "(어린이실 ~17:00)"처럼 괄호 안에 시각이 있으면 실패 처리
    // 점심시간 괄호는 위 LUNCH가 따로 처리하니 예외 (parse()에서 "점심" 포함이면 통과)
    private static final Pattern TIME_IN_PAREN = Pattern.compile("\\([^)]*\\d{1,2}:\\d{2}[^)]*\\)");

    private static final Pattern DAY_RANGE = Pattern.compile("([월화수목금토일])~([월화수목금토일])"); // [요일 범위] "화~금"
    private static final Pattern DAY_CHAR = Pattern.compile("[월화수목금토일]"); // [요일 한 글자] "월,수,금", "화목토"에서 낱개 요일 찾기

    // [평일·주말 뒤에 요일이 바로 옴] "평일 : 화~금 09:00~18:00" → '평일'(월~금)이 아니라 화~금만
    // (?=...)는 "뒤에 요일 글자가 있을 때만"이라는 뜻, 그 글자는 소비하지 않음
    private static final Pattern WEEKDAY_OR_WEEKEND_THEN_DAY = Pattern.compile("^(평일|주말)\\s*:?\\s*(?=[월화수목금토일])");
    
    private static final Pattern DIGIT = Pattern.compile("\\d"); // 숫자 하나라도 있는지

    // 이 말이 있으면 바로 실패 (2-3 표: 계절별·자료실별·야간 별도 등)
    private static final List<String> FAIL_WORDS = List.of("동절기", "하절기", "1~2월", "주만", "자료실", "연장", "야간", "리모델링",
            "시간 정보 없음");

    public HoursParseResult parse(String raw) {
        if (raw == null) {
            return HoursParseResult.fail("시간 없음");
        }

        String s = normalize(raw); // 원문(raw)을 정규화
        if (s.isEmpty() || !DIGIT.matcher(s).find()) {
            return HoursParseResult.fail("시간 없음");
        }

        for (String word : FAIL_WORDS) { // 제외 문구 포함 여부 검사
            if (s.contains(word)) {
                return HoursParseResult.fail("규칙 밖 문구: " + word);
            }
        }

        if (NTH_WEEK.matcher(s).find()) {
            return HoursParseResult.fail("n번째 주 운영");
        }

        if (TIME_IN_PAREN.matcher(s).find() && !s.contains("점심")) {
            return HoursParseResult.fail("괄호 안 예외 시간");
        }

        // 점심시간은 떼어 두었다가 마지막에 구간을 둘로 나눔
        int[] lunch = null;
        Matcher lm = LUNCH.matcher(s);
        if (lm.find()) {
            lunch = new int[] { toMinute(lm.group(2), lm.group(3)), toMinute(lm.group(5), lm.group(6)) };
            s = s.substring(0, lm.start()) + s.substring(lm.end());
        }

        // 요일(1~7) → 그 요일의 구간들(정렬 + 중복 제거)
        Map<Integer, TreeSet<Range>> rows = new TreeMap<>();
        Matcher m = RANGE.matcher(s);
        int pos = 0;
        int count = 0;
        Set<Integer> prev = null;
        while (m.find()) {
            String spec = s.substring(pos, m.start()); // 구간 바로 앞 글자 = 요일
            Set<Integer> days = readDays(spec);
            if (days == null) {
                if (prev != null) {
                    days = prev; // "10:00~13:00, 14:00~17:00"의 두 번째
                } else if (count == 0 && strip(spec, " ,:/").isEmpty()) {
                    days = allDays(); // 요일 없음 = 매일
                } else {
                    return HoursParseResult.fail("요일 해석 실패: " + spec);
                }
            }
            int oh = Integer.parseInt(m.group(1)); // 여는 시간
            int om = Integer.parseInt(m.group(2)); // 여는 분
            int ch = Integer.parseInt(m.group(4)); // 닫는 시간
            int cm = Integer.parseInt(m.group(5)); // 닫는 분
            if (oh > 24 || ch > 24 || om > 59 || cm > 59) {
                return HoursParseResult.fail("시각 범위 밖");
            }
            int open = oh * 60 + om;
            int close = ch * 60 + cm;
            if (open >= END_OF_DAY || close > END_OF_DAY) {
                return HoursParseResult.fail("시각 범위 밖");
            }

            int end = m.end();
            Matcher after = DAY_AFTER_RANGE.matcher(s.substring(m.end()));
            if (after.lookingAt()) { // "10:00~14:00(토)"
                days = readDays(after.group(1));
                if (days == null) {
                    return HoursParseResult.fail("요일 해석 실패: " + after.group(1));
                }
                end = m.end() + after.end();
            }

            boolean overnight;
            if (close == 0) {
                // "09:00~00:00", "18:00~익일 00:00" = 자정까지. 파이썬 시제품엔 없던 보완(지금 데이터엔 없음):
                // 00:00 그대로 두면 close_time > open_time 검사(ERD 4-7)에 걸려 저장이 안 돼요
                close = END_OF_DAY;
                overnight = false;
            } else {
                overnight = m.group(3) != null || close <= open;
            }
            for (int d : days) {
                if (overnight) {
                    add(rows, d, open, END_OF_DAY); // 그날 여는 시각 ~ 24:00
                    add(rows, d % 7 + 1, 0, close); // 다음 요일 00:00 ~ 닫는 시각
                } else {
                    add(rows, d, open, close);
                }
            }
            prev = days;
            pos = end;
            count++;
        }
        if (count == 0) {
            return HoursParseResult.fail("시간 형식 없음");
        }
        String tail = s.substring(pos);
        if (DIGIT.matcher(tail).find()) {
            return HoursParseResult.fail("남은 문구: " + tail.strip());
        }

        if (lunch != null) {
            for (TreeSet<Range> ranges : rows.values()) {
                for (Range r : new ArrayList<>(ranges)) {
                    if (r.open() < lunch[0] && lunch[1] < r.close()) {
                        ranges.remove(r);
                        ranges.add(new Range(r.open(), lunch[0]));
                        ranges.add(new Range(lunch[1], r.close()));
                    }
                }
            }
        }
        return HoursParseResult.success(toSlots(rows));
    }

    /*
     * 매주 쉬는 요일(closedWeekdays, 예 "MON")의 줄은 뺌 (규칙 3-2).
     * n번째 주 휴관은 빼지 않음 (지금 운영 중 계산 때 날짜로 따짐).
     */
    public List<HoursSlot> removeClosedDays(List<HoursSlot> slots, String closedWeekdays) {
        if (closedWeekdays == null || closedWeekdays.isBlank()) {
            return slots;
        }
        Set<Integer> closed = new TreeSet<>();
        for (String code : closedWeekdays.split(",")) {
            closed.add(ClosedDayParser.WEEKDAY_CODES.indexOf(code.strip()) + 1);
        }
        return slots.stream().filter(slot -> !closed.contains(slot.weekday())).toList();
    }

    // ---- 아래는 안에서만 쓰는 도우미 ----

    /* 그 요일 안에서 [여는 분, 닫는 분]. 정렬 순서 = 여는 시각 → 닫는 시각 */
    private record Range(int open, int close) implements Comparable<Range> {
        @Override
        public int compareTo(Range other) {
            return open != other.open ? Integer.compare(open, other.open) : Integer.compare(close, other.close);
        }
    }

    private static void add(Map<Integer, TreeSet<Range>> rows, int weekday, int open, int close) {
        rows.computeIfAbsent(weekday, k -> new TreeSet<>()).add(new Range(open, close));
    }

    private static List<HoursSlot> toSlots(Map<Integer, TreeSet<Range>> rows) {
        List<HoursSlot> slots = new ArrayList<>();
        for (Map.Entry<Integer, TreeSet<Range>> e : rows.entrySet()) {
            int period = 1;
            for (Range r : e.getValue()) {
                slots.add(new HoursSlot(e.getKey(), period++, toTime(r.open()), toTime(r.close())));
            }
        }
        return slots;
    }

    private static LocalTime toTime(int minute) {
        if (minute >= END_OF_DAY) {
            return LocalTime.of(23, 59, 59); // 24:00 → 23:59:59 (ERD 4-7)
        }
        return LocalTime.of(minute / 60, minute % 60);
    }

    private static int toMinute(String hour, String minute) {
        return Integer.parseInt(hour) * 60 + Integer.parseInt(minute);
    }

    private static Set<Integer> allDays() {
        return new TreeSet<>(List.of(1, 2, 3, 4, 5, 6, 7));
    }

    /* 정리 규칙 N1~N8 (2-2 표) */
    static String normalize(String raw) {
        // 줄바꿈 없는 공백(NBSP)·전각 공백을 보통 공백으로 (자바 정규식 \s는 파이썬과 달리 둘 다 공백으로 안 봐요. 지금 데이터엔 없음)
        String s = raw.replace('\u00A0', ' ').replace('\u3000', ' ').strip();
        s = s.replace("～", "~").replace("∼", "~").replace("·", ",").replace("–", "~"); // N1, N3
        s = s.replaceAll("(\\d{1,2}:\\d{2})\\s*\\?\\s*(\\d{1,2}:\\d{2})", "$1~$2"); // N2 09:00?17:00
        s = s.replaceAll("([월화수목금토일])\\?", "$1,"); // N3 월?수?금
        s = s.replaceAll("(\\d{1,2})::(\\d{2})", "$1:$2"); // N4 10::00
        s = Pattern.compile("(\\d{1,2}):(\\d)(?!\\d)").matcher(s)
                .replaceAll(r -> r.group(1) + ":" + r.group(2) + "0"); // N4 13:0
        s = s.replaceAll("(?<!\\d)(\\d{2})(\\d{2})(?![\\d:])", "$1:$2"); // N5 1200
        s = s.replaceAll("(\\d{1,2}:\\d{2})시", "$1"); // N6 17:00시
        s = s.replaceAll("(\\d{1,2})시", "$1:00"); // N6 17시
        s = s.replaceAll("\\s*~\\s*", "~"); // N7 띄어쓰기
        s = s.replaceAll("([월화수목금토일])(요일)?\\s*-\\s*([월화수목금토일])", "$1~$3"); // N8 월-목
        return s;
    }

    /* 구간 앞 글자 → 요일 집합. 요일이 없으면 null (2-2 5번) */
    static Set<Integer> readDays(String spec) {
        spec = spec.replace("요일", "");
        spec = spec.replaceAll("평일\\s*\\(([^)]*)\\)", "$1"); // 평일(화~금) → 화~금
        spec = spec.replace("(", " ").replace(")", " ");
        spec = strip(spec, " ,/:");
        if (spec.isEmpty()) {
            return null;
        }
        if (spec.contains("매일")) {
            return allDays();
        }
        Matcher m = WEEKDAY_OR_WEEKEND_THEN_DAY.matcher(spec);
        if (m.lookingAt()) { // "평일 : 화~금" → 화~금만
            return dayChars(spec.substring(m.end()));
        }
        Set<Integer> result = dayChars(spec.replaceAll("평일|주말", ""));
        if (spec.contains("평일")) {
            result.addAll(List.of(1, 2, 3, 4, 5));
        }
        if (spec.contains("주말")) {
            result.addAll(List.of(6, 7));
        }
        return result.isEmpty() ? null : result;
    }

    /* "화~금", "월,수,금", "화목토", "일~월"(거꾸로) → 요일 번호 */
    static Set<Integer> dayChars(String text) {
        Set<Integer> out = new TreeSet<>();
        Matcher m = DAY_RANGE.matcher(text);
        while (m.find()) {
            int from = DAY_CHARS.indexOf(m.group(1)) + 1;
            int to = DAY_CHARS.indexOf(m.group(2)) + 1;
            if (from <= to) {
                for (int d = from; d <= to; d++) {
                    out.add(d);
                }
            } else { // 일~월 = 일, 월
                for (int d = from; d <= 7; d++) {
                    out.add(d);
                }
                for (int d = 1; d <= to; d++) {
                    out.add(d);
                }
            }
        }
        Matcher one = DAY_CHAR.matcher(DAY_RANGE.matcher(text).replaceAll(""));
        while (one.find()) {
            out.add(DAY_CHARS.indexOf(one.group()) + 1);
        }
        return out;
    }

    /* 파이썬 str.strip(chars)와 같음: 양쪽 끝에서 chars에 든 글자를 지움 */
    static String strip(String s, String chars) {
        int start = 0;
        int end = s.length();
        while (start < end && chars.indexOf(s.charAt(start)) >= 0) {
            start++;
        }
        while (end > start && chars.indexOf(s.charAt(end - 1)) >= 0) {
            end--;
        }
        return s.substring(start, end);
    }
}
