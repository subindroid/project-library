package com.mercury.backend.sync.rule;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalTime;

import org.junit.jupiter.api.Test;

import com.mercury.backend.external.seoul.SeoulLibraryRow;
import com.mercury.backend.library.domain.LibraryStatus;
import com.mercury.backend.library.domain.LibraryType;
import com.mercury.backend.library.dto.CollectedLibrary;
import com.mercury.backend.sync.domain.IssueType;

/*
 * [5.2b] 서울 한 줄 점검 규칙 (데이터 점검 규칙 v6 1장). DB·네트워크 없이 돌아가요
 */
class SeoulLibraryRowCheckerTest {

    private final SeoulLibraryRowChecker checker = new SeoulLibraryRowChecker(new HoursParser(), new ClosedDayParser());

    /* 정상 한 줄을 만들고, 테스트마다 칸 하나만 바꿔 씀 */
    private static SeoulLibraryRow row(String name, String phone, String homepage, String hours, String closed,
            String type, String lat, String lng) {
        return new SeoulLibraryRow("1001", name, "0008", "강남구", "서울특별시 강남구 어딘가 1", phone, homepage,
                hours, closed, type, lat, lng);
    }

    private static SeoulLibraryRow normal() {
        return row("테스트작은도서관", "02-123-4567", "http://lib.example.kr", "평일 : 09:00~18:00, 주말 : 09:00~17:00",
                "매주 월요일 및 법정공휴일", "작은도서관", "37.5", "127.0");
    }

    @Test
    void 정상_줄은_그대로_통과하고_월요일은_운영시간에서_빠진다() {
        SeoulLibraryRowChecker.Checked c = checker.check(normal());

        assertThat(c.excluded()).isFalse();
        assertThat(c.fixed()).isFalse();
        assertThat(c.issues()).isEmpty();
        CollectedLibrary d = c.data();
        assertThat(d.libraryType()).isEqualTo(LibraryType.SMALL);
        assertThat(d.status()).isEqualTo(LibraryStatus.OPEN);
        assertThat(d.lat()).isEqualByComparingTo(new BigDecimal("37.5"));
        assertThat(d.hoursParseOk()).isTrue();
        assertThat(d.closedWeekdays()).isEqualTo("MON");
        assertThat(d.closedOnHoliday()).isTrue();
        assertThat(d.hours()).noneMatch(h -> h.weekday() == 1);                 // 월요일 줄 없음 (3-2)
        assertThat(d.hours()).anyMatch(h -> h.weekday() == 6 && h.closeTime().equals(LocalTime.of(17, 0)));
    }

    @Test
    void R1_폐관은_제외() {
        SeoulLibraryRowChecker.Checked c = checker.check(row("[폐관]수서동작은도서관", null, null, "평일 : 10:00~17:00",
                null, "작은도서관", "37.5", "127.0"));

        assertThat(c.excluded()).isTrue();
        assertThat(c.issues()).singleElement().satisfies(i -> {
            assertThat(i.type()).isEqualTo(IssueType.EXCLUDED);
            assertThat(i.ruleCode()).isEqualTo("R1");
        });
    }

    @Test
    void R1_서울_원본_오타_페관도_제외() {
        SeoulLibraryRowChecker.Checked c = checker.check(row("[페관] 송중문화정보도서관", null, null, "평일 : 10:00~17:00",
                null, "공공도서관", "37.5", "127.0"));

        assertThat(c.excluded()).isTrue();
        assertThat(c.issues()).singleElement().satisfies(i -> assertThat(i.ruleCode()).isEqualTo("R1"));
    }

    @Test
    void R2_좌표가_비면_제외() {
        SeoulLibraryRowChecker.Checked c = checker.check(row("이름", null, null, null, null, "작은도서관", "", "127.0"));

        assertThat(c.excluded()).isTrue();
        assertThat(c.issues().get(0).ruleCode()).isEqualTo("R2");
    }

    @Test
    void R3_서울_밖_좌표는_좌표만_비우고_저장() {
        SeoulLibraryRowChecker.Checked c = checker.check(row("이름", null, null, "평일 : 09:00~18:00", null,
                "작은도서관", "35.1", "129.0"));

        assertThat(c.excluded()).isFalse();
        assertThat(c.data().lat()).isNull();
        assertThat(c.data().lng()).isNull();
        assertThat(c.issues()).extracting(i -> i.ruleCode()).containsExactly("R3");
    }

    @Test
    void R5_빈값_정리와_전화_모양() {
        SeoulLibraryRowChecker.Checked c = checker.check(row(" 이름 ", "123.4567", "없음", "평일 : 09:00~18:00", "-",
                "작은도서관", "37.5", "127.0"));

        assertThat(c.fixed()).isTrue();
        assertThat(c.data().name()).isEqualTo("이름");
        assertThat(c.data().phone()).isEqualTo("02-123-4567");
        assertThat(c.data().homepageUrl()).isNull();
        assertThat(c.data().closedRaw()).isNull();
        assertThat(SeoulLibraryRowChecker.cleanPhone("02)123-4567")).isEqualTo("02-123-4567");
        assertThat(SeoulLibraryRowChecker.cleanPhone("070-1234-5678")).isEqualTo("070-1234-5678");
        assertThat(SeoulLibraryRowChecker.cleanPhone("1588-1234")).isEqualTo("1588-1234");
        assertThat(SeoulLibraryRowChecker.cleanPhone("1644-3227")).isEqualTo("1644-3227");
        assertThat(SeoulLibraryRowChecker.cleanPhone("02-916-9193(내선 323)")).isEqualTo("02-916-9193(내선 323)");
        assertThat(SeoulLibraryRowChecker.cleanPhone("02.2230-2921")).isEqualTo("02-2230-2921");
    }

    @Test
    void R9_홈페이지에_http를_붙인다() {
        SeoulLibraryRowChecker.Checked c = checker.check(row("이름", null, "lib.example.kr", "평일 : 09:00~18:00", null,
                "작은도서관", "37.5", "127.0"));

        assertThat(c.fixed()).isTrue();
        assertThat(c.data().homepageUrl()).isEqualTo("http://lib.example.kr");
    }

    @Test
    void R6_휴관중은_파싱하지_않는다() {
        SeoulLibraryRowChecker.Checked c = checker.check(row("이름", null, null, "휴관중", "휴관중", "작은도서관", "37.5", "127.0"));

        assertThat(c.data().status()).isEqualTo(LibraryStatus.CLOSED_TEMP);
        assertThat(c.data().hoursParseOk()).isFalse();
        assertThat(c.data().hours()).isEmpty();
        assertThat(c.issues()).isEmpty();                                       // 휴관중은 R7·R8 줄을 안 남김
    }

    @Test
    void R7_해석_못하는_운영시간은_실패로_표시() {
        SeoulLibraryRowChecker.Checked c = checker.check(row("이름", null, null,
                "평일 : 1~2월:10:00~17:00, 3~12월:10:00~18:00", null, "공공도서관", "37.5", "127.0"));

        assertThat(c.excluded()).isFalse();
        assertThat(c.data().libraryType()).isEqualTo(LibraryType.PUBLIC);
        assertThat(c.data().hoursParseOk()).isFalse();
        assertThat(c.data().hours()).isEmpty();
    }

    @Test
    void 자정_넘김_줄이_빠지면_순번을_1부터_다시_매긴다() {
        SeoulLibraryRowChecker.Checked c = checker.check(row("이름", null, null,
                "평일 : 06:00~익일 01:00, 주말 : 06:00~익일 01:00", "월요일", "작은도서관", "37.5", "127.0"));   // 1157

        assertThat(c.data().hours()).filteredOn(h -> h.weekday() == 2)              // 화요일: 월요일 밤 줄은 빠짐
                .singleElement()
                .satisfies(h -> {
                    assertThat(h.period()).isEqualTo(1);
                    assertThat(h.openTime()).isEqualTo(LocalTime.of(6, 0));
                });
        assertThat(c.data().hours()).filteredOn(h -> h.weekday() == 3).extracting(h -> h.period()).containsExactly(1, 2);
    }

    @Test
    void R8_평일_토요일_휴관() {
        SeoulLibraryRowChecker.Checked c = checker.check(row("이름", null, null, "일요일 : 09:00~18:00", "평일, 토요일",
                "작은도서관", "37.5", "127.0"));

        assertThat(c.data().closedWeekdays()).isEqualTo("MON,TUE,WED,THU,FRI,SAT");
        assertThat(c.data().hours()).allMatch(h -> h.weekday() == 7);           // 일요일만 남음 (430)
    }
}
