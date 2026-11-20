package com.mercury.backend.sync.rule;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

import com.mercury.backend.external.seoul.SeoulLibraryRow;
import com.mercury.backend.library.domain.LibraryStatus;
import com.mercury.backend.library.domain.LibraryType;
import com.mercury.backend.library.dto.CollectedLibrary;
import com.mercury.backend.library.dto.HoursData;
import com.mercury.backend.sync.domain.IssueType;
import com.mercury.backend.sync.dto.IssueData;

import lombok.RequiredArgsConstructor;

/*
 * [5.2b] 서울 도서관 한 줄 점검 (데이터 점검 규칙 v6 1장 R1~R3, R5, R6~R9)
 * DB를 안 보는 규칙만 여기서 해요. DB를 봐야 하는 R4(연결)·R10(사라짐)은 LibrarySyncService.
 * 순서대로 적용하고, 앞에서 제외되면 뒤 규칙은 안 봐요.
 */
@Component
@RequiredArgsConstructor
public class SeoulLibraryRowChecker {

    // R3 서울 범위 (규칙 1장 R3)
    private static final BigDecimal LAT_MIN = new BigDecimal("37.4");
    private static final BigDecimal LAT_MAX = new BigDecimal("37.72");
    private static final BigDecimal LNG_MIN = new BigDecimal("126.7");
    private static final BigDecimal LNG_MAX = new BigDecimal("127.3");

    // R5 전화: 지역번호 없는 "123-4567" (규칙 1-2)
    private static final Pattern NO_AREA_CODE = Pattern.compile("^\\d{3,4}-\\d{4}$");
    private static final Pattern REPRESENTATIVE = Pattern.compile("^1[5-9]\\d{2}-\\d{4}$");     // 1588-1234, 1644-3227

    private final HoursParser hoursParser;
    private final ClosedDayParser closedDayParser;

    /* 한 줄 점검 결과: 제외면 data = null */
    public record Checked(CollectedLibrary data, boolean fixed, List<IssueData> issues) {
        public boolean excluded() {
            return data == null;
        }
    }

    public Checked check(SeoulLibraryRow row) {
        List<IssueData> issues = new ArrayList<>();
        String seqNo = clean(row.seqNo());
        String name = clean(row.name());
        String hoursRaw = clean(row.hoursRaw());

        // R1 폐관 / 계정용 행 → 제외. "[페관]"은 서울 원본 오타 (11/20 실제 수집에서 1건, #55 리뷰)
        if (name != null && (name.startsWith("[폐관]") || name.startsWith("[페관]"))) {
            return excluded(issues, "R1", seqNo, name, "폐관");
        }
        if (hoursRaw != null && hoursRaw.contains("검색 제외")) {
            return excluded(issues, "R1", seqNo, hoursRaw, "계정용 행");
        }
        // R2 꼭 있어야 하는 값이 비었음 → 제외
        if (seqNo == null || name == null || clean(row.lat()) == null || clean(row.lng()) == null) {
            return excluded(issues, "R2", seqNo, name, "일련번호·이름·위도·경도 중 빈 값");
        }
        LibraryType type = toType(clean(row.typeName()));
        if (type == null) {   // 공공도 작은도 아님 (지금 데이터엔 없음) [제안]
            return excluded(issues, "R2", seqNo, row.typeName(), "도서관 구분을 모름");
        }

        boolean fixed = false;

        // R3 좌표가 서울 밖이거나 숫자가 아니면 좌표만 비움 (지도에서만 빠짐). XCNTS가 위도, YDNTS가 경도
        BigDecimal lat = toNumber(row.lat());
        BigDecimal lng = toNumber(row.lng());
        if (lat == null || lng == null || !inSeoul(lat, lng)) {
            issues.add(new IssueData(IssueType.FIXED, "R3", seqNo, row.lat() + "," + row.lng(), "좌표가 서울 범위 밖 → 좌표 비움"));
            lat = null;
            lng = null;
            fixed = true;
        }

        // R5 빈 값 정리 + 전화 모양 (건수만, 줄은 안 남김)
        String phone = cleanPhone(clean(row.phone()));
        String homepage = clean(row.homepageUrl());
        String closedRaw = clean(row.closedRaw());
        String address = clean(row.address());
        if (!same(phone, row.phone()) || !same(homepage, row.homepageUrl()) || !same(hoursRaw, row.hoursRaw())
                || !same(closedRaw, row.closedRaw()) || !same(address, row.address()) || !same(name, row.name())) {
            fixed = true;
        }

        // R9 홈페이지에 http:// 붙이기 (건수만)
        if (homepage != null && !homepage.startsWith("http://") && !homepage.startsWith("https://")) {
            homepage = "http://" + homepage;
            fixed = true;
        }

        // R6 휴관중
        boolean closedTemp = (hoursRaw != null && hoursRaw.contains("휴관중")) || (closedRaw != null && closedRaw.contains("휴관중"));
        LibraryStatus status = closedTemp ? LibraryStatus.CLOSED_TEMP : LibraryStatus.OPEN;

        // R8 휴관일 파싱 (실패해도 원문은 closed_raw에 남음). "해석 불가"만 줄을 남기고 빈 값·휴관중은 안 남김
        ClosedDayResult closed = closedDayParser.parse(closedRaw);
        if (!closed.ok() && !"빈 값".equals(closed.memo()) && !"휴관중".equals(closed.memo())) {
            issues.add(new IssueData(IssueType.FIXED, "R8", seqNo, closedRaw, "휴관일 해석 실패: " + closed.memo()));
        }

        // R7 운영시간 파싱. 휴관중이면 안 함 (규칙 2-1 표: 휴관중은 파싱 안 함, hours_parse_ok = FALSE)
        boolean parseOk = false;
        String failMemo = "휴관중";
        List<HoursData> hours = List.of();
        if (!closedTemp) {
            HoursParseResult parsed = hoursParser.parse(hoursRaw);
            parseOk = parsed.ok();
            failMemo = parsed.memo();
            if (parseOk) {
                hours = renumber(hoursParser.removeClosedDays(parsed.slots(), closed.closedWeekdays()));   // 3-2 휴관 요일 빼기
            }
        }

        CollectedLibrary data = new CollectedLibrary(seqNo, name, address, clean(row.districtCode()), phone, homepage,
                hoursRaw, closedRaw, type, status, lat, lng, parseOk, failMemo, hours,
                closed.closedWeekdays(), closed.closedOnHoliday(), closed.closedNthRule());
        return new Checked(data, fixed, issues);
    }

    /*
     * 요일마다 구간 순번(period)을 1부터 다시 매김
     * 예) 1157 화요일: 원래 [00:00~01:00(1), 06:00~23:59(2)]인데 월요일 휴관이라 새벽 줄이 빠지면
     *     06:00~23:59만 남는데 순번이 2로 남아요 → 1로 (초기 데이터와 같은 모양)
     */
    static List<HoursData> renumber(List<HoursSlot> slots) {
        List<HoursData> result = new ArrayList<>();
        Map<Integer, Integer> next = new HashMap<>();
        slots.stream()
                .sorted(Comparator.comparingInt(HoursSlot::weekday).thenComparing(HoursSlot::openTime))
                .forEach(s -> {
                    int period = next.merge(s.weekday(), 1, Integer::sum);   // 그 요일의 몇 번째 줄인지
                    result.add(new HoursData(s.weekday(), period, s.openTime(), s.closeTime()));
                });
        return result;
    }

    private static Checked excluded(List<IssueData> issues, String rule, String seqNo, String raw, String reason) {
        issues.add(new IssueData(IssueType.EXCLUDED, rule, seqNo, raw, reason));
        return new Checked(null, false, issues);
    }

    /* R5: "없음", "-", 빈 글자, 공백만 → null, 앞뒤 공백 제거 */
    static String clean(String value) {
        if (value == null) {
            return null;
        }
        String s = value.strip();
        if (s.isEmpty() || s.equals("없음") || s.equals("-")) {
            return null;
        }
        return s;
    }

    /*
     * R5 전화 (규칙 1-2): "02.123.4567"·"02)123-4567" → "02-123-4567",
     * 지역번호 없는 "123-4567" → "02-123-4567" (1588·1644 같은 대표번호, 070·010이면 그대로).
     * "~8", "(내선 3)"처럼 덧붙은 건 손대지 않음
     */
    static String cleanPhone(String phone) {
        if (phone == null) {
            return null;
        }
        String s = phone.replaceFirst("^(\\d{2,4})\\)\\s*", "$1-")      // 맨 앞 "02)" → "02-" (뒤쪽 "(내선 3)" 괄호는 그대로)
                .replaceAll("(?<=\\d)\\.(?=\\d)", "-");                  // 숫자 사이 점 → "-"
        // 1588·1644 같은 대표번호(15xx·16xx·18xx-xxxx)는 지역번호를 안 붙임
        if (NO_AREA_CODE.matcher(s).matches() && !REPRESENTATIVE.matcher(s).matches()) {
            s = "02-" + s;
        }
        return s;
    }

    /* 문자열 좌표 → 소수 7자리 (DB DECIMAL(10,7)과 같은 모양). 숫자가 아니면 null */
    static BigDecimal toNumber(String value) {
        String s = clean(value);
        if (s == null) {
            return null;
        }
        try {
            return new BigDecimal(s).setScale(7, RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static boolean inSeoul(BigDecimal lat, BigDecimal lng) {
        return lat.compareTo(LAT_MIN) >= 0 && lat.compareTo(LAT_MAX) <= 0
                && lng.compareTo(LNG_MIN) >= 0 && lng.compareTo(LNG_MAX) <= 0;
    }

    private static LibraryType toType(String typeName) {
        if ("공공도서관".equals(typeName)) {
            return LibraryType.PUBLIC;
        }
        if ("작은도서관".equals(typeName)) {
            return LibraryType.SMALL;
        }
        return null;
    }

    /* 정리 전후가 같은가 (null과 "" 둘 다 "없음"으로 봄) */
    private static boolean same(String after, String before) {
        String b = (before == null || before.isEmpty()) ? null : before;
        return after == null ? b == null : after.equals(b);
    }
}