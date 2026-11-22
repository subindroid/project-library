package com.mercury.backend.sync.rule;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.mercury.backend.event.domain.EventValues;
import com.mercury.backend.external.seoul.SeoulEventRow;
import com.mercury.backend.sync.domain.IssueType;
import com.mercury.backend.sync.rule.EventRowChecker.Checked;
import com.mercury.backend.sync.rule.EventRowChecker.Kind;

/* 문화행사 한 줄 점검 (E1~E14). 오늘 = 2026-11-18 로 고정 */
class EventRowCheckerTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 18);
    private static final String HOME = "https://culture.seoul.go.kr/culture/culture/cultureEvent/view.do?cultcode=160001&menuNo=200008";

    /* 기본 한 줄 (책 행사, 정상). 칸 하나씩 바꿔 가며 확인 */
    private static SeoulEventRow row(String title, String start, String end, String target, String isFree,
            String orgLink, String homepage, String lat, String lng) {
        return new SeoulEventRow(title, "강남구립 개포도서관 2층", "강남구", "교육/체험",
                start, end, "10:00~12:00", target, "", isFree, "그림책을 함께 읽어요", orgLink,
                "https://culture.seoul.go.kr/img.jpg", homepage, lat, lng);
    }

    private static SeoulEventRow ok() {
        return row("그림책 읽기 교실", "2026-11-20 00:00:00.0", "2026-12-24 00:00:00.0", "어린이", "무료",
                "", HOME, "37.4787364", "127.0574235");
    }

    @Test
    void 정상_행사는_값을_정리해서_넘긴다() {
        Checked c = EventRowChecker.check(ok(), TODAY);

        assertThat(c.kind()).isEqualTo(Kind.OK);
        assertThat(c.issues()).isEmpty();
        assertThat(c.event().sourceKey()).isEqualTo("160001");            // E7
        EventValues v = c.event().values();
        assertThat(v.startDate()).isEqualTo(LocalDate.of(2026, 11, 20)); // E10
        assertThat(v.endDate()).isEqualTo(LocalDate.of(2026, 12, 24));
        assertThat(v.lat()).isEqualTo(new BigDecimal("37.4787364"));      // E11 LAT = 위도
        assertThat(v.lng()).isEqualTo(new BigDecimal("127.0574235"));     //     LOT = 경도
        assertThat(v.free()).isTrue();                                    // E9
        assertThat(v.feeRaw()).isNull();                                  // E13 "" → null
        assertThat(v.linkUrl()).isEqualTo(HOME);                          // E12 ORG_LINK 없으면 HMPG_ADDR
        assertThat(v.category()).isEqualTo("교육/체험");
        assertThat(v.timeRaw()).isEqualTo("10:00~12:00");
    }

    @Test
    void 책_행사가_아니면_기록_없이_빠진다() {
        SeoulEventRow concert = new SeoulEventRow("재즈 콘서트", "아트홀", "기타", "콘서트", "2026-12-24 00:00:00.0",
                "2026-12-24 00:00:00.0", "19:30", "성인", "", "유료", "", "", "", HOME, "37.55", "127.15");
        Checked c = EventRowChecker.check(concert, TODAY);
        assertThat(c.kind()).isEqualTo(Kind.NOT_BOOK);
        assertThat(c.issues()).isEmpty();
    }

    @Test
    void 날짜가_없거나_거꾸로면_제외_기록() {
        Checked noEnd = EventRowChecker.check(row("그림책 교실", "2026-11-20 00:00:00.0", "", "어린이", "무료", "", HOME, "", ""), TODAY);
        assertThat(noEnd.kind()).isEqualTo(Kind.EXCLUDED);
        assertThat(noEnd.issues()).singleElement().satisfies(i -> {
            assertThat(i.ruleCode()).isEqualTo("E1");
            assertThat(i.type()).isEqualTo(IssueType.EXCLUDED);
            assertThat(i.targetKey()).isEqualTo("160001");
        });

        Checked reversed = EventRowChecker.check(row("그림책 교실", "2026-12-24 00:00:00.0", "2026-11-20 00:00:00.0", "어린이", "무료", "", HOME, "", ""), TODAY);
        assertThat(reversed.issues()).singleElement().satisfies(i -> assertThat(i.ruleCode()).isEqualTo("E2"));
    }

    @Test
    void cultcode가_없으면_제외_기록() {
        Checked c = EventRowChecker.check(row("그림책 교실", "2026-11-20 00:00:00.0", "2026-12-24 00:00:00.0", "어린이", "무료",
                "", "https://culture.seoul.go.kr/", "", ""), TODAY);
        assertThat(c.kind()).isEqualTo(Kind.EXCLUDED);
        assertThat(c.issues()).singleElement().satisfies(i -> assertThat(i.ruleCode()).isEqualTo("E7"));
    }

    @Test
    void 이미_끝난_행사는_조용히_건너뛴다() {
        Checked c = EventRowChecker.check(row("그림책 교실", "2026-10-01 00:00:00.0", "2026-11-17 00:00:00.0", "어린이", "무료", "", HOME, "", ""), TODAY);
        assertThat(c.kind()).isEqualTo(Kind.ENDED);
        assertThat(c.issues()).isEmpty();

        Checked today = EventRowChecker.check(row("그림책 교실", "2026-10-01 00:00:00.0", "2026-11-18 00:00:00.0", "어린이", "무료", "", HOME, "", ""), TODAY);
        assertThat(today.kind()).isEqualTo(Kind.OK);                       // 오늘 끝나는 행사는 아직 보여요
    }

    @Test
    void 끝난_옛_행사는_날짜가_거꾸로여도_기록_안_한다() {
        // [11/22] 실제 수집 E2 예: "2024-04-01 ~ 2024-03-29" → 끝난 행사라 E2 이슈 없이 건너뜀
        Checked c = EventRowChecker.check(row("그림책 교실", "2024-04-01 00:00:00.0", "2024-03-29 00:00:00.0", "어린이", "무료", "", HOME, "", ""), TODAY);
        assertThat(c.kind()).isEqualTo(Kind.ENDED);
        assertThat(c.issues()).isEmpty();
    }

    @Test
    void 서울_밖_좌표는_비우고_알린다() {
        Checked c = EventRowChecker.check(row("그림책 교실", "2026-11-20 00:00:00.0", "2026-12-24 00:00:00.0", "어린이", "무료",
                "", HOME, "127.0574235", "37.4787364"), TODAY);                   // 위도·경도를 거꾸로 넣은 경우
        assertThat(c.kind()).isEqualTo(Kind.OK);
        assertThat(c.event().values().lat()).isNull();
        assertThat(c.event().values().lng()).isNull();
        assertThat(c.issues()).singleElement().satisfies(i -> {
            assertThat(i.ruleCode()).isEqualTo("E11");
            assertThat(i.type()).isEqualTo(IssueType.FIXED);
        });
        assertThat(c.fixed()).isEqualTo(1);
    }

    @Test
    void 요금을_모르면_null로_두고_대상_규칙에_없으면_알린다() {
        Checked c = EventRowChecker.check(row("그림책 교실", "2026-11-20 00:00:00.0", "2026-12-24 00:00:00.0", "가족", "기타",   // [11/22] 제한없음은 이제 규칙에 있어서 '가족'으로 바꿈
                "https://lib.example.com/event/1", HOME, "", ""), TODAY);
        assertThat(c.event().values().free()).isNull();                   // E9: 무료로 가정하지 않음
        assertThat(c.event().values().linkUrl()).isEqualTo("https://lib.example.com/event/1");   // E12 ORG_LINK 먼저
        assertThat(c.issues()).singleElement().satisfies(i -> {
            assertThat(i.ruleCode()).isEqualTo("E14");
            assertThat(i.reason()).contains("가족");
        });
        assertThat(c.fixed()).isEqualTo(2);                               // E9 + E14
    }

    @Test
    void 링크에_http가_없으면_붙인다() {
        Checked c = EventRowChecker.check(row("그림책 교실", "2026-11-20 00:00:00.0", "2026-12-24 00:00:00.0", "어린이", "무료",
                "www.lib.example.com/event/1", HOME, "", ""), TODAY);
        assertThat(c.event().values().linkUrl()).isEqualTo("http://www.lib.example.com/event/1");
        assertThat(EventRowChecker.withScheme("https://a.com")).isEqualTo("https://a.com");
        assertThat(EventRowChecker.withScheme(null)).isNull();
    }

    @Test
    void cultcode와_날짜_모양() {
        assertThat(EventRowChecker.cultcode("https://a/view.do?cultcode=158770&menuNo=200008")).isEqualTo("158770");
        assertThat(EventRowChecker.cultcode("https://a/view.do?menuNo=1&cultcode=99")).isEqualTo("99");
        assertThat(EventRowChecker.cultcode("https://a/view.do?menuNo=1")).isNull();
        assertThat(EventRowChecker.toDate("2026-12-24 00:00:00.0")).isEqualTo(LocalDate.of(2026, 12, 24));
        assertThat(EventRowChecker.toDate("2026.12.24")).isNull();
    }
}
