package com.mercury.backend.library.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.mercury.backend.library.domain.LibraryHours;
import com.mercury.backend.library.domain.LibraryStatus;

/*
 * "지금 운영 중" 계산 테스트 (스프링 없이 도는 단위 테스트)
 * 날짜 참고: 2026-11-09 = 월요일(11월 둘째 월요일), 2026-11-14 = 토요일
 */
class OpenNowCalculatorTest {

    private final OpenNowCalculator calculator = new OpenNowCalculator();

    // 월~금 09:00~18:00, 토 09:00~13:00 인 도서관의 운영 구간 (library는 계산에 안 써서 null)
    private final List<LibraryHours> weekdayHours = List.of(
            hours(1, 9, 0, 18, 0), hours(2, 9, 0, 18, 0), hours(3, 9, 0, 18, 0),
            hours(4, 9, 0, 18, 0), hours(5, 9, 0, 18, 0), hours(6, 9, 0, 13, 0));

    private static LibraryHours hours(int weekday, int oh, int om, int ch, int cm) {
        return new LibraryHours(null, weekday, 1, LocalTime.of(oh, om), LocalTime.of(ch, cm));
    }

    private Boolean open(List<LibraryHours> h, String nthRule, Boolean closedOnHoliday, String now, boolean holiday) {
        return calculator.isOpen(LibraryStatus.OPEN, true, closedOnHoliday, nthRule, h, LocalDateTime.parse(now), holiday);
    }

    @Test
    void 평일_낮은_열림() {
        assertThat(open(weekdayHours, null, null, "2026-11-10T14:00", false)).isTrue();   // 화 14:00
    }

    @Test
    void 평일_밤은_닫힘() {
        assertThat(open(weekdayHours, null, null, "2026-11-10T19:00", false)).isFalse();  // 화 19:00
    }

    @Test
    void 닫는_시각_딱_그때는_닫힘() {
        assertThat(open(weekdayHours, null, null, "2026-11-10T18:00", false)).isFalse();  // 18:00 마감
        assertThat(open(weekdayHours, null, null, "2026-11-10T09:00", false)).isTrue();   // 09:00 개관
    }

    @Test
    void 운영_구간이_없는_요일은_닫힘() {
        assertThat(open(weekdayHours, null, null, "2026-11-15T10:00", false)).isFalse();  // 일요일
    }

    @Test
    void 자정까지_여는_곳은_23시59분에도_열림() {   // 24:00 마감 = 23:59:59로 저장 (ERD 4-7)
        List<LibraryHours> h = List.of(new LibraryHours(null, 2, 1, LocalTime.of(9, 0), LocalTime.of(23, 59, 59)));
        assertThat(open(h, null, null, "2026-11-10T23:59:30", false)).isTrue();
    }

    @Test
    void 점심시간에는_닫힘() {   // 10:00~13:00, 14:00~18:00
        List<LibraryHours> h = List.of(
                new LibraryHours(null, 2, 1, LocalTime.of(10, 0), LocalTime.of(13, 0)),
                new LibraryHours(null, 2, 2, LocalTime.of(14, 0), LocalTime.of(18, 0)));
        assertThat(open(h, null, null, "2026-11-10T13:30", false)).isFalse();
        assertThat(open(h, null, null, "2026-11-10T14:30", false)).isTrue();
    }

    @Test
    void 둘째_넷째_월요일은_닫힘() {
        assertThat(open(weekdayHours, "2,4:MON", null, "2026-11-09T10:00", false)).isFalse(); // 11/9 = 둘째 월요일
        assertThat(open(weekdayHours, "2,4:MON", null, "2026-11-02T10:00", false)).isTrue();  // 11/2 = 첫째 월요일
    }

    @Test
    void 공휴일_휴관인_곳은_공휴일에_닫힘() {
        assertThat(open(weekdayHours, null, true, "2026-11-10T10:00", true)).isFalse();
        assertThat(open(weekdayHours, null, false, "2026-11-10T10:00", true)).isTrue();   // 공휴일에도 여는 곳
        assertThat(open(weekdayHours, null, null, "2026-11-10T10:00", true)).isTrue();    // 모르면 운영시간대로
    }

    @Test
    void 휴관중이면_운영시간과_상관없이_닫힘() {
        assertThat(calculator.isOpen(LibraryStatus.CLOSED_TEMP, true, null, null, weekdayHours,
                LocalDateTime.parse("2026-11-10T14:00"), false)).isFalse();
    }

    @Test
    void 운영시간을_못_읽은_곳은_모름() {
        assertThat(calculator.isOpen(LibraryStatus.OPEN, false, null, null, List.of(),
                LocalDateTime.parse("2026-11-10T14:00"), false)).isNull();
    }
}