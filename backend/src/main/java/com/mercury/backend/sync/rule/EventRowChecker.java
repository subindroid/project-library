package com.mercury.backend.sync.rule;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.mercury.backend.event.domain.EventValues;
import com.mercury.backend.event.domain.TargetGroupRule;
import com.mercury.backend.event.dto.CollectedEvent;
import com.mercury.backend.external.seoul.SeoulEventRow;
import com.mercury.backend.sync.domain.IssueType;
import com.mercury.backend.sync.dto.IssueData;

/*
 * [6.1] 문화행사 한 줄 점검 (데이터 점검 규칙 v6 6-1, E1~E14)
 * 순서 (규칙 6-1 첫 문단): E4·E5로 책 행사만 고름 → E1 → E3 (끝난 행사는 조용히 건너뜀) → E2·E7 (빠지면 제외 기록)
 *                        → E9~E13 값 정리 → E14 대상 규칙 확인
 *   [11/22] E3을 E2·E7 앞으로 옮김 (옛 행사의 날짜 오류가 매일 이슈로 쌓이지 않게)
 * 줄마다 결과는 4가지: NOT_BOOK(책 행사 아님, 기록 없음) / EXCLUDED(제외, 기록) / ENDED(이미 끝남, 기록 없음) / OK
 */
public final class EventRowChecker {

    public enum Kind { NOT_BOOK, EXCLUDED, ENDED, OK }

    /* 점검 결과. OK일 때만 event가 있어요. fixed = 보정 건수(E9 요금 모름, E11 좌표, E14 대상) */
    public record Checked(Kind kind, CollectedEvent event, List<IssueData> issues, int fixed) {
    }

    // E7: 문화포털 주소의 cultcode=158770 → "158770"
    private static final Pattern CULTCODE = Pattern.compile("[?&]cultcode=(\\d+)");

    // E11: 서울 범위 (도서관 R3과 같은 값, SeoulLibraryRowChecker)
    private static final BigDecimal LAT_MIN = new BigDecimal("37.4");
    private static final BigDecimal LAT_MAX = new BigDecimal("37.72");
    private static final BigDecimal LNG_MIN = new BigDecimal("126.7");
    private static final BigDecimal LNG_MAX = new BigDecimal("127.3");

    private EventRowChecker() {
    }

    public static Checked check(SeoulEventRow row, LocalDate today) {
        // E4·E5: 책 행사가 아니면 여기서 끝 (19,000여 건, 기록 안 함)
        if (!EventKeywordRule.isBookEvent(row.title(), row.place(), row.orgName())) {
            return new Checked(Kind.NOT_BOOK, null, List.of(), 0);
        }
        String title = clean(row.title());
        String sourceKey = cultcode(row.homepage());
        String keyForLog = sourceKey != null ? sourceKey : cut(title, 50);

        // E1: 제목·시작일·종료일 중 하나라도 없음
        LocalDate start = toDate(row.startDate());
        LocalDate end = toDate(row.endDate());
        if (title == null || start == null || end == null) {
            return excluded("E1", keyForLog, row.title() + " / " + row.startDate() + " / " + row.endDate(),
                    "제목·시작일·종료일 중 빈 값(또는 날짜 모양이 아님)");
        }
        // E3: 이미 끝난 행사는 새로 넣지 않음 (이미 있는 행은 그대로 둠 → 90일 뒤 정리 작업이 지움)
        // [11/22] E2·E7보다 먼저 봐요. 첫 실제 수집에서 E2 13건이 전부 2022~2024년에 끝난 옛 행사였음
        //         (끝난 행사는 어차피 안 넣으니, 매일 같은 13건을 관리자 이슈로 쌓을 필요가 없어요)
        if (end.isBefore(today)) {
            return new Checked(Kind.ENDED, null, List.of(), 0);
        }
        // E2: 종료일이 시작일보다 앞
        if (end.isBefore(start)) {
            return excluded("E2", keyForLog, row.startDate() + " ~ " + row.endDate(), "날짜 오류: " + cut(title, 100));
        }
        // E7: 중복 키(cultcode)가 없으면 같은 행사인지 알 수 없어서 제외 (9장 ⑤ 제안)
        if (sourceKey == null) {
            return excluded("E7", keyForLog, row.homepage(), "HMPG_ADDR에 cultcode 없음: " + cut(title, 100));
        }

        List<IssueData> issues = new ArrayList<>();
        int fixed = 0;

        // E9: 유무료. 빈 요금을 무료로 가정하지 않음
        Boolean free = toFree(row.isFree());
        if (free == null) {
            fixed++;                                         // 관리자 '요금 빈칸' 검색 대상. 건수만
        }

        // E11: LAT = 위도, LOT = 경도 (도서관 API와 반대!). 서울 밖이면 null
        BigDecimal lat = SeoulLibraryRowChecker.toNumber(row.lat());
        BigDecimal lng = SeoulLibraryRowChecker.toNumber(row.lng());
        if (lat != null && lng != null && !inSeoul(lat, lng)) {
            issues.add(new IssueData(IssueType.FIXED, "E11", sourceKey, row.lat() + "," + row.lng(),
                    "서울 범위 밖 좌표 → 비움: " + cut(title, 100)));
            fixed++;
            lat = null;
            lng = null;
        } else if (lat == null || lng == null) {
            lat = null;                                      // 한쪽만 있으면 둘 다 비움
            lng = null;
        }

        // E12: 링크 = ORG_LINK, 없으면 문화포털 상세(HMPG_ADDR)
        // [11/19 추가] "www.…"처럼 http가 빠져 오면 화면 <a href>가 우리 사이트 안 주소로 가서 http:// 붙임 (도서관 R9와 같은 규칙)
        String link = withScheme(clean(row.orgLink()));
        if (link == null) {
            link = withScheme(clean(row.homepage()));
        }

        // E13: 빈 값 → null, DB 칸 길이에 맞춰 자름
        String target = cut(clean(row.target()), 200);
        EventValues values = new EventValues(
                cut(title, 300),
                cut(clean(row.place()), 300),
                lat, lng, start, end,
                cut(clean(row.timeText()), 200),             // E10: 시간은 원문 그대로
                target,
                free,
                cut(clean(row.fee()), 200),
                cut(clean(row.category()), 50),
                clean(row.program()),                        // TEXT 칸이라 안 자름
                cut(link, 500),
                cut(withScheme(clean(row.mainImage())), 500));

        // E14: 대상 규칙(ERD 4-9) 어느 줄에도 안 맞으면 저장은 하고 관리자에게 알림
        if (TargetGroupRule.classify(target).isEmpty()) {
            issues.add(new IssueData(IssueType.FIXED, "E14", sourceKey, target,
                    "대상 규칙에 없는 표현: " + (target == null ? "(빈 값)" : cut(target, 150))));
            fixed++;
        }
        return new Checked(Kind.OK, new CollectedEvent(sourceKey, values), issues, fixed);
    }

    /* "…/view.do?cultcode=158770&menuNo=200008" → "158770". 없으면 null */
    static String cultcode(String homepage) {
        if (homepage == null) {
            return null;
        }
        Matcher m = CULTCODE.matcher(homepage);
        return m.find() ? m.group(1) : null;
    }

    /* E10: "2026-12-24 00:00:00.0" → 2026-12-24. 앞 10글자가 날짜 모양이 아니면 null */
    static LocalDate toDate(String value) {
        String s = clean(value);
        if (s == null || s.length() < 10) {
            return null;
        }
        try {
            return LocalDate.parse(s.substring(0, 10));
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /* E9: "무료" → true, "유료" → false, 그 밖·빈칸 → null */
    static Boolean toFree(String value) {
        String s = clean(value);
        if ("무료".equals(s)) {
            return Boolean.TRUE;
        }
        if ("유료".equals(s)) {
            return Boolean.FALSE;
        }
        return null;
    }

    /* 빈 글자·공백만 → null, 앞뒤 공백 제거 (도서관 R5와 같은 규칙) */
    static String clean(String value) {
        return SeoulLibraryRowChecker.clean(value);
    }

    /* E12 [11/19]: http:// 나 https:// 로 시작 안 하면 http:// 붙이기 (도서관 R9와 같음). null은 그대로 */
    static String withScheme(String url) {
        if (url == null || url.startsWith("http://") || url.startsWith("https://")) {
            return url;
        }
        return "http://" + url;
    }

    static String cut(String value, int max) {
        if (value == null || value.length() <= max) {
            return value;
        }
        return value.substring(0, max);
    }

    private static boolean inSeoul(BigDecimal lat, BigDecimal lng) {
        return lat.compareTo(LAT_MIN) >= 0 && lat.compareTo(LAT_MAX) <= 0
                && lng.compareTo(LNG_MIN) >= 0 && lng.compareTo(LNG_MAX) <= 0;
    }

    private static Checked excluded(String rule, String key, String raw, String reason) {
        IssueData issue = new IssueData(IssueType.EXCLUDED, rule, cut(key, 50), cut(raw, 500), cut(reason, 200));
        return new Checked(Kind.EXCLUDED, null, List.of(issue), 0);
    }
}
