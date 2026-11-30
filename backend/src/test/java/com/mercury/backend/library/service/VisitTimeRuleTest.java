package com.mercury.backend.library.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.library.domain.LibraryHours;
import com.mercury.backend.library.service.VisitTimeRule.Choice;
import com.mercury.backend.library.service.VisitTimeRule.DayGroup;
import com.mercury.backend.library.service.VisitTimeRule.Slot;

/* [7.1] 고른 요일·시간대에 "2시간 이상 이어서" 열려 있나 (DB 없이 운영 구간만 넣어 봄) */
class VisitTimeRuleTest {

    @Test
    void 저녁_18시부터_20시까지면_딱_2시간이라_맞음() {
        List<LibraryHours> hours = List.of(hours(2, "09:00", "20:00"));          // 화요일만
        assertThat(VisitTimeRule.matchedSlots(hours, choice("WEEKDAY", "EVENING"))).containsExactly("WEEKDAY_EVENING");
    }

    @Test
    void 저녁_19시에_닫으면_1시간이라_안_맞음() {
        List<LibraryHours> hours = List.of(hours(2, "09:00", "19:00"));
        assertThat(VisitTimeRule.matchedSlots(hours, choice("WEEKDAY", "EVENING"))).isEmpty();
    }

    @Test
    void 점심시간으로_끊긴_두_구간은_더하지_않음() {
        // 오전 09~12 시간대: 09:00~10:30(1.5시간) + 11:00~12:00(1시간) → 이어서 2시간이 아님
        List<LibraryHours> hours = List.of(hours(6, "09:00", "10:30"), hours(6, "11:00", "18:00"));
        assertThat(VisitTimeRule.matchedSlots(hours, choice("SAT", "MORNING"))).isEmpty();
        assertThat(VisitTimeRule.matchedSlots(hours, choice("SAT", "AFTERNOON"))).containsExactly("SAT_AFTERNOON");
    }

    @Test
    void 평일은_월부터_금_중_하루라도_되면_맞음() {
        List<LibraryHours> hours = List.of(hours(3, "09:00", "22:00"));          // 수요일만 밤까지
        assertThat(VisitTimeRule.matchedSlots(hours, choice("WEEKDAY", "EVENING"))).containsExactly("WEEKDAY_EVENING");
        assertThat(VisitTimeRule.matchedSlots(hours, choice("SAT", "EVENING"))).isEmpty();      // 토요일은 없음
    }

    @Test
    void 자정_마감_23시59분59초는_24시로_봄() {
        List<LibraryHours> hours = List.of(hours(7, "19:00", "23:59:59"));       // 일 19~24시: 저녁 18~21과 2시간 겹침
        assertThat(VisitTimeRule.matchedSlots(hours, choice("SUN", "EVENING"))).containsExactly("SUN_EVENING");
    }

    @Test
    void 여러_짝은_요일_순서_그다음_시간대_순서() {
        List<LibraryHours> hours = List.of(hours(1, "09:00", "22:00"), hours(6, "09:00", "13:00"));
        Choice c = VisitTimeRule.parse(List.of("SAT", "WEEKDAY"), List.of("EVENING", "MORNING"));
        assertThat(VisitTimeRule.matchedSlots(hours, c))
                .containsExactly("SAT_MORNING", "WEEKDAY_EVENING", "WEEKDAY_MORNING");   // 보낸 순서 그대로
    }

    @Test
    void 글자_읽기_소문자_공백_중복도_받아줌() {
        Choice c = VisitTimeRule.parse(List.of(" weekday", "WEEKDAY"), List.of("evening"));
        assertThat(c.days()).containsExactly(DayGroup.WEEKDAY);
        assertThat(c.slots()).containsExactly(Slot.EVENING);
    }

    @Test
    void 둘_다_없으면_null_하나만_있거나_모르는_글자면_400() {
        assertThat(VisitTimeRule.parseOrNull(null, List.of())).isNull();
        assertField(() -> VisitTimeRule.parseOrNull(List.of("SAT"), null), "slots");
        assertField(() -> VisitTimeRule.parseOrNull(null, List.of("EVENING")), "days");
        assertField(() -> VisitTimeRule.parseOrNull(List.of("MON"), List.of("EVENING")), "days");    // 요일은 묶음만
        assertField(() -> VisitTimeRule.parseOrNull(List.of("SAT"), List.of("NIGHT")), "slots");
        assertField(() -> VisitTimeRule.parse(null, null), "days");                              // LIB-04는 꼭 있어야
    }

    private static void assertField(Runnable call, String field) {
        assertThatThrownBy(call::run).isInstanceOfSatisfying(BusinessException.class,
                e -> assertThat(e.getDetail()).isEqualTo(Map.of("field", field)));
    }

    private static Choice choice(String day, String slot) {
        return VisitTimeRule.parse(List.of(day), List.of(slot));
    }

    private static LibraryHours hours(int weekday, String open, String close) {
        return new LibraryHours(null, weekday, 1, LocalTime.parse(open), LocalTime.parse(close));
    }
}
