package com.mercury.backend.admin.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.mercury.backend.library.domain.LibraryHours;

/* [8.2] 관리자 도서관 상세 응답의 작은 변환들 */
class AdminLibraryDetailResponseTest {

    private static LibraryHours h(int weekday, int period, String open, String close) {
        return new LibraryHours(null, weekday, period, LocalTime.parse(open), LocalTime.parse(close));
    }

    @Test
    void 같은_요일_구간은_한_묶음() {
        List<AdminLibraryDetailResponse.DayHours> days = AdminLibraryDetailResponse.toDayHours(List.of(
                h(1, 1, "09:00", "12:00"), h(1, 2, "13:00", "18:00"), h(3, 1, "09:00", "23:59:59")));

        assertThat(days).hasSize(2);
        assertThat(days.get(0).day()).isEqualTo("MON");
        assertThat(days.get(0).periods()).hasSize(2);
        assertThat(days.get(1).day()).isEqualTo("WED");
        assertThat(days.get(1).periods().get(0).close()).isEqualTo("24:00");   // 23:59:59 → 24:00
    }

    @Test
    void 휴관_요일_글자를_목록으로() {
        assertThat(AdminLibraryDetailResponse.splitDays("MON,SAT")).containsExactly("MON", "SAT");
        assertThat(AdminLibraryDetailResponse.splitDays(null)).isEmpty();
        assertThat(AdminLibraryDetailResponse.splitDays("")).isEmpty();
    }
}
