package com.mercury.backend.sync.rule;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.aggregator.ArgumentsAccessor;
import org.junit.jupiter.params.provider.CsvFileSource;

/*
 * 운영시간·휴관일 파서 테스트 (스프링 없이 도는 단위 테스트)
 * 1) 문서 2-5 표의 대표 예시 몇 개
 * 2) 도서관 1,338곳 전체를 정답지 CSV와 비교 (같아야 함)
 *    정답지 = 10/26 파이썬 결과(옛날 결과) + 11/9에 바뀐 줄 (C1 자료실 6곳, 자정 넘김 1157·1323, 휴관일 낱말 15곳)
 */
class HoursParserTest {

    private final HoursParser hoursParser = new HoursParser();
    private final ClosedDayParser closedDayParser = new ClosedDayParser();

    @Test
    void 기본형() {
        HoursParseResult result = hoursParser.parse("평일 : 09:00~18:00, 주말 : 09:00~17:00");

        assertThat(result.ok()).isTrue();
        assertThat(result.slots()).hasSize(7);
        assertThat(result.slots().get(0)).isEqualTo(new HoursSlot(1, 1, LocalTime.of(9, 0), LocalTime.of(18, 0)));
        assertThat(result.slots().get(6)).isEqualTo(new HoursSlot(7, 1, LocalTime.of(9, 0), LocalTime.of(17, 0)));
    }

    @Test
    void 점심시간은_두_구간으로() {   // 2-5 표 35번 (1329)
        HoursParseResult result = hoursParser.parse("월~금 10:00 ~ 18:00 (점심시간 13:00 ~ 14:00)");

        assertThat(result.slots()).contains(
                new HoursSlot(1, 1, LocalTime.of(10, 0), LocalTime.of(13, 0)),
                new HoursSlot(1, 2, LocalTime.of(14, 0), LocalTime.of(18, 0)));
    }

    @Test
    void 자정_넘김은_다음_요일로() {   // 2-5 표 36번 (1157)
        HoursParseResult result = hoursParser.parse("평일 : 06:00~익일 01:00, 주말 : 06:00~익일 01:00");

        assertThat(result.slots()).contains(
                new HoursSlot(1, 2, LocalTime.of(6, 0), LocalTime.of(23, 59, 59)),
                new HoursSlot(2, 1, LocalTime.of(0, 0), LocalTime.of(1, 0)));
    }

    @Test
    void 끝이_00시면_자정까지() {   // 파이썬엔 없던 보완. 00:00으로 두면 DB 검사(close > open)에 걸림
        HoursParseResult result = hoursParser.parse("평일 : 09:00~00:00");

        assertThat(result.slots()).hasSize(5);
        assertThat(result.slots().get(0)).isEqualTo(new HoursSlot(1, 1, LocalTime.of(9, 0), LocalTime.of(23, 59, 59)));
    }

    @Test
    void 괄호_안_예외_시간은_실패() {   // 2-5 표 39번 (25)
        HoursParseResult result = hoursParser.parse("평일 : 09:00~22:00(월요일은 09:00~18:00), 주말 : 09:00~17:00");

        assertThat(result.ok()).isFalse();
        assertThat(result.memo()).isEqualTo("괄호 안 예외 시간");
        assertThat(result.slots()).isEmpty();
    }

    @Test
    void 자료실_시간은_떼고_기본_시간만() {   // [C1, 11/9] 점검 규칙 2-4 (560 송파글마루)
        HoursParseResult result = hoursParser.parse("평일 : 09:00~22:00, 주말 : 09:00~20:00 어린이자료실: 09:00~18:00");

        assertThat(result.ok()).isTrue();
        assertThat(result.slots()).hasSize(7);   // 어린이자료실 09:00~18:00은 안 들어감
        assertThat(result.slots().get(0)).isEqualTo(new HoursSlot(1, 1, LocalTime.of(9, 0), LocalTime.of(22, 0)));
        assertThat(result.slots().get(6)).isEqualTo(new HoursSlot(7, 1, LocalTime.of(9, 0), LocalTime.of(20, 0)));
    }

    @Test
    void 맨_앞_자료실_이름은_이름만_지움() {   // [C1] 1320 강동중앙: "열린자료실 평일 …"이 기본 시간
        HoursParseResult result = hoursParser.parse("열린자료실 평일 09:00~22:00, 어린이자료실 평일 09:00~20:00, 주말 09:00~17:00");

        assertThat(result.ok()).isTrue();
        assertThat(result.slots()).contains(
                new HoursSlot(1, 1, LocalTime.of(9, 0), LocalTime.of(22, 0)),
                new HoursSlot(6, 1, LocalTime.of(9, 0), LocalTime.of(17, 0)));
        assertThat(result.slots()).hasSize(7);   // 평일에 09:00~20:00 줄이 더 생기지 않음
    }

    @Test
    void 자정_넘긴_새벽_줄은_전날_영업으로_봄() {   // [1157, 11/9] 점검 규칙 3-2
        List<HoursSlot> slots = hoursParser.parse("평일 : 06:00~익일 01:00, 주말 : 06:00~익일 01:00").slots();

        List<HoursSlot> result = hoursParser.removeClosedDays(slots, "MON");

        // 월 00:00~01:00 = 일요일 밤 영업 → 남김
        assertThat(result).contains(new HoursSlot(1, 1, LocalTime.of(0, 0), LocalTime.of(1, 0)));
        // 월 06:00~24:00 = 월요일 영업 → 뺌
        assertThat(result).doesNotContain(new HoursSlot(1, 2, LocalTime.of(6, 0), LocalTime.of(23, 59, 59)));
        // 화 00:00~01:00 = 월요일 밤 영업(월요일은 휴관) → 뺌
        assertThat(result).doesNotContain(new HoursSlot(2, 1, LocalTime.of(0, 0), LocalTime.of(1, 0)));
    }

    @Test
    void 요일이_아닌_월_일_글자는_휴관_요일로_안_읽음() {   // [11/9 버그 수정] 502·561·1146
        assertThat(closedDayParser.parse("매주 월요일, 법정공휴일 및 근로자의날(5월1일), 창립기념일(12월1일)").closedWeekdays())
                .isEqualTo("MON");   // '기념일'의 '일' ≠ 일요일
        assertThat(closedDayParser.parse("매주 월요일 / 일요일을 제외한 법정공휴일, 도서관사정에 의한 임시휴관일").closedWeekdays())
                .isEqualTo("MON");   // '휴관일'의 '일' ≠ 일요일
        assertThat(closedDayParser.parse("월요일, 명절 당일").closedWeekdays())
                .isEqualTo("MON");   // '당일'의 '일' ≠ 일요일
        assertThat(closedDayParser.parse("매월 마지막주 일요일 및 법정 공휴일").memo())
                .isEqualTo("해석 불가");   // 75: '매월'의 '월' ≠ 월요일, "마지막 주"는 closed_nth_rule로 못 적음 → 관리자 확인
    }

    @Test
    void 평일은_월화수목금으로_읽음() {   // [11/12 버그 수정] 430 무지개영어도서관
        assertThat(closedDayParser.parse("평일, 토요일").closedWeekdays())
                .isEqualTo("MON,TUE,WED,THU,FRI,SAT");   // '평일'의 '일' ≠ 일요일
    }

    @Test
    void 휴관일_n번째_주() {   // 3-1 표 R8-5
        ClosedDayResult result = closedDayParser.parse("매월 둘째, 넷째 월요일, 법정공휴일");

        assertThat(result.closedNthRule()).isEqualTo("2,4:MON");
        assertThat(result.closedOnHoliday()).isTrue();
    }

    @Test
    void 매주_휴관_요일은_운영시간에서_뺌() {   // 3-2
        List<HoursSlot> slots = hoursParser.parse("평일 : 09:00~22:00").slots();
        String closed = closedDayParser.parse("매주 월요일").closedWeekdays();

        List<HoursSlot> result = hoursParser.removeClosedDays(slots, closed);

        assertThat(closed).isEqualTo("MON");
        assertThat(result).extracting(HoursSlot::weekday).containsExactly(2, 3, 4, 5);
    }

    /*
     * CSV 한 줄 = 도서관 하나. 칸 순서:
     * 0 library_id, 1 도서관명, 2 구분, 3 운영시간 원문, 4 hours_parse_ok(TRUE/FALSE/-), 5 파싱 메모,
     * 6 최종 운영(휴관 요일 뺀 뒤), 7 정기 휴관일 원문, 8 closed_weekdays, 9 closed_on_holiday, 10 closed_nth_rule, 11 휴관일 메모
     */
    @ParameterizedTest(name = "{0} {1}")
    @CsvFileSource(resources = "/hours/hours_parse_expected_v6.csv", numLinesToSkip = 1)
    void 정답지와_같다(ArgumentsAccessor row) {
        String hoursRaw = nullToEmpty(row.getString(3));
        String expectedOk = row.getString(4);
        String closedRaw = nullToEmpty(row.getString(7));

        // 휴관일
        ClosedDayResult closed = closedDayParser.parse(closedRaw);
        assertThat(closed.memo()).isEqualTo(row.getString(11));
        assertThat(nullToEmpty(closed.closedWeekdays())).isEqualTo(nullToEmpty(row.getString(8)));
        assertThat(closed.closedOnHoliday() == null ? "" : closed.closedOnHoliday().toString().toUpperCase())
                .isEqualTo(nullToEmpty(row.getString(9)));
        assertThat(nullToEmpty(closed.closedNthRule())).isEqualTo(nullToEmpty(row.getString(10)));

        // 운영시간 ("-" = 휴관중이라 파싱 안 함)
        if ("-".equals(expectedOk)) {
            return;
        }
        HoursParseResult hours = hoursParser.parse(hoursRaw);
        assertThat(hours.ok()).isEqualTo("TRUE".equals(expectedOk));
        assertThat(hours.memo()).isEqualTo(row.getString(5));
        if (hours.ok()) {
            List<HoursSlot> finalSlots = hoursParser.removeClosedDays(hours.slots(), closed.closedWeekdays());
            // 파이썬은 자정 넘김 끝을 23:59로 적었고, 자바는 23:59:59(화면 24:00)로 담음
            String expected = row.getString(6).replace("23:59", "24:00");
            assertThat(format(finalSlots)).isEqualTo(expected);
        }
    }

    /* 파이썬 export.py 의 fmt()와 같은 모양: "월화수목금 09:00~18:00 / 토일 09:00~17:00" */
    private static String format(List<HoursSlot> slots) {
        Map<String, StringBuilder> groups = new LinkedHashMap<>();
        for (int day = 1; day <= 7; day++) {
            List<String> ranges = new ArrayList<>();
            for (HoursSlot slot : slots) {
                if (slot.weekday() == day) {
                    ranges.add(time(slot.openTime()) + "~" + time(slot.closeTime()));
                }
            }
            String key = ranges.isEmpty() ? "휴관" : String.join(", ", ranges);
            groups.computeIfAbsent(key, k -> new StringBuilder()).append(HoursParser.DAY_CHARS.charAt(day - 1));
        }
        List<String> parts = new ArrayList<>();
        groups.forEach((ranges, days) -> parts.add(days + " " + ranges));
        return String.join(" / ", parts);
    }

    private static String time(LocalTime t) {
        return t.equals(LocalTime.of(23, 59, 59)) ? "24:00" : String.format("%02d:%02d", t.getHour(), t.getMinute());
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }
}
