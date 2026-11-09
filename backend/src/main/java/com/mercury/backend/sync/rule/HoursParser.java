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

/*
 * 운영시간 원문 → 요일별 구간 (데이터 점검 규칙 v6 2장 R7, WBS 5.3)
 * 모르는 형식은 억지로 읽지 않고 실패로 돌려줌 → hours_parse_ok = FALSE, 관리자가 직접 입력.
 */
@Component
public class HoursParser {

    static final String DAY_CHARS = "월화수목금토일";      // 1=월 ... 7=일
    private static final int END_OF_DAY = 24 * 60;        // 24:00을 분으로 = 1440
    private static final LocalTime END_TIME = LocalTime.of(23, 59, 59);   // 24:00을 LocalTime으로 (ERD 4-7)

    // 시간 구간 "09:00~18:00", "06:00~익일 01:00"
    // 그룹: 1 여는 시, 2 여는 분, 3 "익일", 4 닫는 시, 5 닫는 분
    private static final String TIME_RANGE = "(\\d{1,2}):(\\d{2})~(익일\\s*)?(\\d{1,2}):(\\d{2})";
    private static final Pattern RANGE = Pattern.compile(TIME_RANGE);
    private static final Pattern LUNCH = Pattern.compile("\\(?점심(시간)?\\s*:?\\s*" + TIME_RANGE + "[^)]*\\)?");
    private static final Pattern DAY_AFTER_RANGE = Pattern.compile("\\s*\\(\\s*([월화수목금토일,\\s]+)\\)");
    private static final Pattern NTH_WEEK = Pattern.compile("\\d,\\d주");
    private static final Pattern TIME_IN_PAREN = Pattern.compile("\\([^)]*\\d{1,2}:\\d{2}[^)]*\\)");
    private static final Pattern DAY_RANGE = Pattern.compile("([월화수목금토일])~([월화수목금토일])");
    private static final Pattern DAY_CHAR = Pattern.compile("[월화수목금토일]");
    private static final Pattern WEEKDAY_OR_WEEKEND_THEN_DAY = Pattern.compile("^(평일|주말)\\s*:?\\s*(?=[월화수목금토일])");
    private static final Pattern DIGIT = Pattern.compile("\\d");

    // [C1, 11/9] 자료실별 시간 → 맨 앞 기본 시간만 (데이터 점검 규칙 2-4)
    // ① 괄호 안에 든 자료실 시간: "09:00~22:00(유아어린이자료실 09:00~18:00, …)"
    private static final Pattern ROOM_IN_PAREN = Pattern.compile("\\([^)]*자료실[^)]*\\)");
    // ② "어린이자료실: 09:00~18:00", "어린이자료실 평일 09:00~20:00", "수요일 종합자료실 연장개관 09:00~21:00"
    private static final Pattern ROOM_SEGMENT =
            Pattern.compile("(?:[월화수목금토일]요일\\s*)?[^\\s,]*자료실[^\\d,]*" + TIME_RANGE);
    // ③ 이름표만: "열린자료실 " (맨 앞에 붙은 건 기본 시간의 이름표라 이름만 지움)
    private static final Pattern ROOM_LABEL = Pattern.compile("[^\\s,]*자료실\\s*:?\\s*");

    // 이 말이 있으면 바로 실패 (2-3 표: 계절별·자료실별·야간 별도 등)
    private static final List<String> FAIL_WORDS =
            List.of("동절기", "하절기", "1~2월", "주만", "자료실", "연장", "야간", "리모델링", "시간 정보 없음");
    // "자료실"은 아래 keepBaseHours()가 먼저 지워서, 남아 있으면(지우지 못한 모양이면) 여전히 실패로 가요

    public HoursParseResult parse(String raw) {
        if (raw == null) {
            return HoursParseResult.fail("시간 없음");
        }
        String s = keepBaseHours(normalize(raw));                     // [C1] 자료실 시간 떼기
        if (s.isEmpty() || !DIGIT.matcher(s).find()) {
            return HoursParseResult.fail("시간 없음");
        }
        for (String word : FAIL_WORDS) {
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
            lunch = new int[] {toMinute(lm.group(2), lm.group(3)), toMinute(lm.group(5), lm.group(6))};
            // substring() 으로 점심 부분 잘라내기
            s = s.substring(0, lm.start()) + s.substring(lm.end());
        }

        // 요일(1~7) → 그 요일의 구간들(정렬 + 중복 제거)
        Map<Integer, TreeSet<Range>> rows = new TreeMap<>();
        Matcher m = RANGE.matcher(s);
        int pos = 0; // 지난 구간이 끝난 위치
        int count = 0; // 찾은 구간 개수
        Set<Integer> prev = null; // 바로 전 구간의 요일
        while (m.find()) {
            String spec = s.substring(pos, m.start());     // 구간 바로 앞 글자 = 요일
            Set<Integer> days = readDays(spec); // "평일 : " 인 경우 -> {1, 2, 3, 4, 5}
            if (days == null) { // 요일 설명이 비어있을 때
                if (prev != null) {
                    days = prev;                            // "10:00~13:00, 14:00~17:00"의 두 번째 =  앞 요일 그대로
                } else if (count == 0 && strip(spec, " ,:/").isEmpty()) {
                    days = allDays();                       // 맨 앞인데 요일 없음 = 매일
                } else {
                    return HoursParseResult.fail("요일 해석 실패: " + spec);
                }
            }
            
            // 시각 꺼내기 + 검사
            int oh = Integer.parseInt(m.group(1));  // 운영 시작 시간
            int om = Integer.parseInt(m.group(2));  // 운영 시작 분
            int ch = Integer.parseInt(m.group(4));  // 운영 끝나는 시간
            int cm = Integer.parseInt(m.group(5));  // 운영 끝나는 분
            if (oh > 24 || ch > 24 || om > 59 || cm > 59) {
                return HoursParseResult.fail("시각 범위 밖"); // "25:00" 같은 경우
            }
            int open = oh * 60 + om; // 분으로 바꾸기
            int close = ch * 60 + cm;
            if (open >= END_OF_DAY || close > END_OF_DAY) {
                return HoursParseResult.fail("시각 범위 밖");
            }

            // 구간 뒤에 요일이 붙은 경우("10:00~14:00(토)")
            int end = m.end();
            Matcher after = DAY_AFTER_RANGE.matcher(s.substring(m.end()));
            if (after.lookingAt()) {                        // 구간 바로 뒤가 "(토)"면
                days = readDays(after.group(1)); // 요일을 뒤에서 읽고
                if (days == null) {
                    return HoursParseResult.fail("요일 해석 실패: " + after.group(1));
                }
                end = m.end() + after.end();    // "(토)"까지 읽은 걸로 침
            }

            // 자정을 넘긴 경우
            boolean overnight;
            if (close == 0) {   // "09:00~00:00" = 자정까지
                // "09:00~00:00", "18:00~익일 00:00" = 자정까지. 
                // 00:00 그대로 두면 close_time > open_time 검사(ERD 4-7)에 걸려 저장이 안 돼요
                close = END_OF_DAY; // 1440으로 바꿔 "그날 24:00까지"
                overnight = false;
            } else {
                // "익일"이 있거나, 닫는 시각이 여는 시각보다 이르면
                overnight = m.group(3) != null || close <= open;
            }
            for (int d : days) {
                if (overnight) {
                    add(rows, d, open, END_OF_DAY);         // 그날 여는 시각 ~ 24:00
                    add(rows, d % 7 + 1, 0, close);         // 다음 요일 00:00 ~ 닫는 시각
                } else {
                    add(rows, d, open, close);
                }
            }
            prev = days;
            pos = end;
            count++;
        }

        // 남은 글자 검사
        if (count == 0) {
            return HoursParseResult.fail("시간 형식 없음"); // 구간을 하나도 못 찾음
        }
        String tail = s.substring(pos); // 마지막 구간 뒤에 남은 글자
        if (DIGIT.matcher(tail).find()) {
            return HoursParseResult.fail("남은 문구: " + tail.strip()); // 숫자가 남았으면 못 읽은 정보가 있다는 뜻
        }

        // 점심 나누기 + 결과
        if (lunch != null) {
            for (TreeSet<Range> ranges : rows.values()) {
                for (Range r : new ArrayList<>(ranges)) {
                    if (r.open() < lunch[0] && lunch[1] < r.close()) { // 점심이 구간 안에 들어 있으면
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
     * [1157, 11/9] 자정을 넘긴 새벽 줄(00:00~)은 "전날 영업"으로 봄 (규칙 3-2: 전날 밤 영업의 연장).
     *   → 그 줄은 자기 요일이 아니라 **전날**이 쉬는 날인지로 남길지 정해요.
     *   예) 1157 일요일 06:00~익일 01:00 + 월요일 휴관 → 월 00:00~01:00은 일요일 영업이라 남김
     *       1323 매일 09:00~익일 06:00 + 토·일 휴관 → 토 00:00~06:00(금요일 밤)은 남기고, 월 00:00~06:00(일요일 밤)은 뺌
     */
    public List<HoursSlot> removeClosedDays(List<HoursSlot> slots, String closedWeekdays) {
        if (closedWeekdays == null || closedWeekdays.isBlank()) {
            return slots;
        }
        Set<Integer> closed = new TreeSet<>();
        for (String code : closedWeekdays.split(",")) {
            closed.add(ClosedDayParser.WEEKDAY_CODES.indexOf(code.strip()) + 1);
        }
        return slots.stream()
                .filter(slot -> !closed.contains(ownerDay(slot, slots)))   // 이 줄의 "주인 요일"이 쉬는 날이면 뺌
                .toList();
    }

    /* [1157] 이 줄은 어느 요일의 영업인가: 전날 밤에서 이어진 새벽 줄이면 전날, 아니면 자기 요일 */
    private static int ownerDay(HoursSlot slot, List<HoursSlot> slots) {
        int prevDay = (slot.weekday() + 5) % 7 + 1;                   // 월(1)의 전날 = 일(7), 화(2)의 전날 = 월(1)
        boolean startsAtMidnight = slot.openTime().equals(LocalTime.MIDNIGHT) && !slot.closeTime().equals(END_TIME);
        boolean prevDayRunsToMidnight = slots.stream()
                .anyMatch(s -> s.weekday() == prevDay && s.closeTime().equals(END_TIME));
        return (startsAtMidnight && prevDayRunsToMidnight) ? prevDay : slot.weekday();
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
            return END_TIME;                                // 24:00 → 23:59:59 (ERD 4-7)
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
        s = s.replace("～", "~").replace("∼", "~").replace("·", ",").replace("–", "~");      // N1, N3
        s = s.replaceAll("(\\d{1,2}:\\d{2})\\s*\\?\\s*(\\d{1,2}:\\d{2})", "$1~$2");          // N2 09:00?17:00
        s = s.replaceAll("([월화수목금토일])\\?", "$1,");                                     // N3 월?수?금
        s = s.replaceAll("(\\d{1,2})::(\\d{2})", "$1:$2");                                    // N4 10::00
        s = Pattern.compile("(\\d{1,2}):(\\d)(?!\\d)").matcher(s)
                .replaceAll(r -> r.group(1) + ":" + r.group(2) + "0");                        // N4 13:0
        s = s.replaceAll("(?<!\\d)(\\d{2})(\\d{2})(?![\\d:])", "$1:$2");                     // N5 1200
        s = s.replaceAll("(\\d{1,2}:\\d{2})시", "$1");                                        // N6 17:00시
        s = s.replaceAll("(\\d{1,2})시", "$1:00");                                            // N6 17시
        s = s.replaceAll("\\s*~\\s*", "~");                                                   // N7 띄어쓰기
        s = s.replaceAll("([월화수목금토일])(요일)?\\s*-\\s*([월화수목금토일])", "$1~$3");    // N8 월-목
        return s;
    }

    /*
     * [C1, 11/9] 자료실별 시간을 지우고 맨 앞 기본 시간만 남김 (데이터 점검 규칙 2-4)
     * 기본 시간보다 뒤에 나온 자료실 시간 = 통째로 지움, 맨 앞(기본 시간 앞) 이름표 = 이름만 지움.
     * 예) "평일 : 09:00~22:00, 주말 : 09:00~20:00 어린이자료실: 09:00~18:00" → "평일 : 09:00~22:00, 주말 : 09:00~20:00 "
     *     "열린자료실 평일 09:00~22:00, 어린이자료실 평일 09:00~20:00, …" → "평일 09:00~22:00, , …"
     */
    static String keepBaseHours(String s) {
        if (!s.contains("자료실")) {
            return s;                                                 // 대부분은 여기서 그대로 끝
        }
        s = ROOM_IN_PAREN.matcher(s).replaceAll(" ");
        StringBuilder out = new StringBuilder();
        Matcher m = ROOM_SEGMENT.matcher(s);
        int last = 0;
        while (m.find()) {
            out.append(s, last, m.start());                           // 자료실 앞 글자는 그대로
            boolean baseAlreadyRead = RANGE.matcher(s.substring(0, m.start())).find();
            if (!baseAlreadyRead) {
                out.append(ROOM_LABEL.matcher(m.group()).replaceFirst(""));   // 맨 앞이면 이름표만 지움
            }                                                         // 뒤에 나왔으면 아무것도 안 붙임 = 통째로 지움
            last = m.end();
        }
        out.append(s.substring(last));
        return out.toString();
    }

    /* 구간 앞 글자 → 요일 집합. 요일이 없으면 null (2-2 5번) */
    static Set<Integer> readDays(String spec) {
        spec = spec.replace("요일", "");
        spec = spec.replaceAll("평일\\s*\\(([^)]*)\\)", "$1");       // 평일(화~금) → 화~금
        spec = spec.replace("(", " ").replace(")", " ");
        spec = strip(spec, " ,/:");
        if (spec.isEmpty()) {
            return null;
        }
        if (spec.contains("매일")) {
            return allDays();
        }
        Matcher m = WEEKDAY_OR_WEEKEND_THEN_DAY.matcher(spec);
        if (m.lookingAt()) {                                          // "평일 : 화~금" → 화~금만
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
            } else {                                                  // 일~월 = 일, 월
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
