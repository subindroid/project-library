package com.mercury.backend.library.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.library.dto.HoursData;
import com.mercury.backend.library.dto.LibraryHoursRequest.Day;
import com.mercury.backend.library.dto.LibraryHoursRequest.Period;

/* [8.2] ADM-09 운영시간 직접 입력 검사 규칙 */
class ManualHoursRuleTest {

    private static Day day(String code, String... times) {   // day("MON", "09:00", "18:00", "19:00", "21:00")
        List<Period> periods = new java.util.ArrayList<>();
        for (int i = 0; i < times.length; i += 2) {
            periods.add(new Period(times[i], times[i + 1]));
        }
        return new Day(code, periods);
    }

    private static Object field(Runnable r) {   // 던진 400의 detail
        try {
            r.run();
        } catch (BusinessException e) {
            return e.getDetail();
        }
        throw new AssertionError("400이 안 남");
    }

    @Test
    void 요일_구간_순서대로_바꾼다() {
        List<HoursData> hours = ManualHoursRule.toHours(List.of(
                day("WED", "13:00", "18:00", "09:00", "12:00"),   // 순서 뒤섞어 보냄
                day("MON", "09:00", "18:00")));

        assertThat(hours).containsExactly(
                new HoursData(1, 1, LocalTime.of(9, 0), LocalTime.of(18, 0)),
                new HoursData(3, 1, LocalTime.of(9, 0), LocalTime.of(12, 0)),
                new HoursData(3, 2, LocalTime.of(13, 0), LocalTime.of(18, 0)));
    }

    @Test
    void 자정_마감은_23시59분59초로() {
        List<HoursData> hours = ManualHoursRule.toHours(List.of(day("SAT", "09:00", "24:00")));

        assertThat(hours.get(0).closeTime()).isEqualTo(LocalTime.of(23, 59, 59));
    }

    @Test
    void 요일이_하나도_없으면_400() {
        assertThat(field(() -> ManualHoursRule.toHours(List.of()))).isEqualTo(Map.of("field", "hours"));
    }

    @Test
    void 없는_요일_코드나_같은_요일_두번은_400() {
        assertThatThrownBy(() -> ManualHoursRule.toHours(List.of(day("MONDAY", "09:00", "18:00"))))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> ManualHoursRule.toHours(List.of(day("MON", "09:00", "12:00"), day("MON", "13:00", "18:00"))))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void 여는_시각이_닫는_시각보다_늦거나_같으면_400() {
        assertThatThrownBy(() -> ManualHoursRule.toHours(List.of(day("MON", "18:00", "09:00"))))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> ManualHoursRule.toHours(List.of(day("MON", "09:00", "09:00"))))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void 시각_모양이_틀리면_400() {
        assertThatThrownBy(() -> ManualHoursRule.toHours(List.of(day("MON", "9:00", "18:00"))))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> ManualHoursRule.toHours(List.of(day("MON", "09:00", "25:00"))))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> ManualHoursRule.toHours(List.of(day("MON", "24:00", "24:00"))))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void 구간이_겹치면_400_붙어있는_건_통과() {
        assertThatThrownBy(() -> ManualHoursRule.toHours(List.of(day("MON", "09:00", "13:00", "12:00", "18:00"))))
                .isInstanceOf(BusinessException.class);
        assertThat(ManualHoursRule.toHours(List.of(day("MON", "09:00", "12:00", "12:00", "18:00")))).hasSize(2);
    }

    @Test
    void 한_요일_구간은_3개까지() {
        assertThatThrownBy(() -> ManualHoursRule.toHours(List.of(
                day("MON", "06:00", "07:00", "08:00", "09:00", "10:00", "11:00", "12:00", "13:00"))))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void 휴관_요일은_월부터_순서대로_글자로() {
        List<HoursData> hours = ManualHoursRule.toHours(List.of(day("TUE", "09:00", "18:00")));

        assertThat(ManualHoursRule.closedWeekdays(List.of("SUN", "MON"), hours)).isEqualTo("MON,SUN");
        assertThat(ManualHoursRule.closedWeekdays(List.of(), hours)).isNull();
        assertThat(ManualHoursRule.closedWeekdays(null, hours)).isNull();
    }

    @Test
    void 운영_요일을_휴관으로_넣으면_400() {
        List<HoursData> hours = ManualHoursRule.toHours(List.of(day("MON", "09:00", "18:00")));

        assertThat(field(() -> ManualHoursRule.closedWeekdays(List.of("MON"), hours)))
                .isEqualTo(Map.of("field", "closedWeekdays"));
    }

    @Test
    void n번째_주_규칙_모양() {
        assertThat(ManualHoursRule.nthRule("2,4:MON")).isEqualTo("2,4:MON");
        assertThat(ManualHoursRule.nthRule("2, 4:MON")).isEqualTo("2,4:MON");   // 띄어쓰기는 지움
        assertThat(ManualHoursRule.nthRule("")).isNull();
        assertThat(ManualHoursRule.nthRule(null)).isNull();
        assertThat(field(() -> ManualHoursRule.nthRule("6:MON"))).isEqualTo(Map.of("field", "closedNthRule"));
        assertThatThrownBy(() -> ManualHoursRule.nthRule("2,4:월")).isInstanceOf(BusinessException.class);
    }
}
