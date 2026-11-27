package com.mercury.backend.ai.service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.mercury.backend.ai.dto.AiSearchAnswer;
import com.mercury.backend.ai.dto.AiSearchResponse.AiConditions;
import com.mercury.backend.ai.dto.AiSearchResponse.KeywordConditions;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.library.dto.DistrictResponse;
import com.mercury.backend.library.dto.LibrarySearchCondition;
import com.mercury.backend.library.dto.LibrarySearchCondition.Quick;
import com.mercury.backend.library.service.LibrarySearchFilter;

/*
 * [7.2] 말로 검색 규칙 모음 (static → 스프링·DB 없이 테스트, AiPickRule과 같음)
 *  ① 문장 검사: 비었으면 400 INVALID_INPUT {field: sentence}, 200자 넘으면 400 SENTENCE_TOO_LONG (NFR-07)
 *  ② AI 답 → 검색 조건: 허용값 밖이면 IllegalArgumentException → 부른 쪽이 키워드 검색으로 (REQ-AI-02 ①)
 *  ③ 화면에 보일 한 줄 summary ("평일 · 19:00~21:00 · 마포구")
 *  ④ AI 실패 때 문장에서 구·도서관 이름 뽑기 (추천 규칙 초안 7-3)
 */
public final class SearchConditionRule {

    public static final int MAX_SENTENCE = 200;                 // NFR-07
    static final int MAX_KEYWORD = 50;                           // LIB-01 keyword 1~50자
    static final List<String> DAY_CODES = List.of("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN");
    static final List<String> QUICK_CODES = List.of("OPEN_NOW", "NIGHT");   // WEEKEND는 안 받음 → 주말 = days SAT,SUN
    private static final List<String> DAY_NAMES = List.of("월", "화", "수", "목", "금", "토", "일");
    private static final Set<String> WEEKDAYS = Set.of("MON", "TUE", "WED", "THU", "FRI");
    private static final Set<String> WEEKEND = Set.of("SAT", "SUN");
    private static final Map<String, String> QUICK_LABELS = Map.of(
            "OPEN_NOW", "지금 운영 중", "NIGHT", "밤 9시 넘어서까지");

    private SearchConditionRule() {
    }

    /* ① 앞뒤 공백을 뺀 문장. 글자 수는 이모지도 1글자 (codePointCount, 6.6 리뷰 300자와 같은 방법) */
    public static String checkSentence(String sentence) {
        if (sentence == null || sentence.isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", "sentence"));
        }
        String s = sentence.strip();
        if (s.codePointCount(0, s.length()) > MAX_SENTENCE) {
            throw new BusinessException(ErrorCode.SENTENCE_TOO_LONG);
        }
        return s;
    }

    /*
     * ② AI 답 → 조건. codeByName = {"마포구" → "0011", …} (DB district 표)
     * 틀린 곳이 있으면 IllegalArgumentException(무엇이 틀렸는지). 마지막에 LIB-01 검사(LibrarySearchFilter.from)를
     * 한 번 더 돌려서 "화면이 이 조건으로 LIB-01을 부르면 400이 나는" 조건은 절대 안 내보내요
     */
    public static AiConditions toConditions(AiSearchAnswer a, Map<String, String> codeByName) {
        List<String> days = sortedCodes(a.days(), DAY_CODES, "days");
        List<String> quick = sortedCodes(a.quick(), QUICK_CODES, "quick");
        String from = blankToNull(a.from());
        String to = blankToNull(a.to());

        String district = null;
        String districtName = blankToNull(a.district());
        if (districtName != null) {
            district = codeByName.get(districtName);
            if (district == null) {
                throw new IllegalArgumentException("모르는 구: " + districtName);
            }
        }

        String keyword = blankToNull(a.keyword());
        if (keyword != null && keyword.replace(" ", "").equals("도서관")) {
            keyword = null;                                   // "도서관"은 거의 모든 이름에 들어 있어서 조건이 아님
        }
        if (keyword != null && keyword.length() > MAX_KEYWORD) {
            throw new IllegalArgumentException("keyword가 50자 넘음");
        }

        if (days.isEmpty() && quick.isEmpty() && from == null && to == null && district == null && keyword == null) {
            throw new IllegalArgumentException("조건이 하나도 없음");     // "맛집 추천해줘" 같은 문장 (7-4 19번)
        }

        // LIB-01과 같은 검사: 시각 모양 "19:00", from < to, from·to 둘 다 있거나 둘 다 없거나
        List<Quick> quickEnums = quick.stream().map(Quick::valueOf).toList();
        try {
            LibrarySearchFilter.from(new LibrarySearchCondition(keyword, district, days, from, to, quickEnums,
                    null, null, null, null, null, null, null));
        } catch (BusinessException e) {
            throw new IllegalArgumentException("LIB-01 검사 실패: " + e.getDetail());
        }
        return new AiConditions(days, from, to, quick, district, keyword);
    }

    /* ③ "평일 · 19:00~21:00 · 지금 운영 중 · 마포구 · '정독'" (있는 것만, 이 순서) */
    public static String summary(AiConditions c, Map<String, String> nameByCode) {
        List<String> parts = new ArrayList<>();
        String days = daysLabel(c.days());
        if (days != null) {
            parts.add(days);
        }
        if (c.from() != null) {
            parts.add(c.from() + "~" + c.to());
        }
        for (String q : c.quick()) {
            parts.add(QUICK_LABELS.get(q));
        }
        if (c.district() != null) {
            parts.add(nameByCode.get(c.district()));
        }
        if (c.keyword() != null) {
            parts.add("'" + c.keyword() + "'");
        }
        return String.join(" · ", parts);
    }

    /*
     * ④ AI 실패 → 문장에서 직접 (추천 규칙 초안 7-3)
     *   구: 25개 구 이름("마포구") 또는 "구"를 뺀 이름("마포")이 들어 있으면. 여럿이면 문장에서 먼저 나온 것
     *       ("중구"는 "중"만으로는 너무 흔해서 "중구"로만)
     *   이름: "도서관"이 들어 있는 낱말("정독도서관에서" → "정독도서관"). 낱말이 "도서관" 하나뿐이면 아님
     *   둘 다 없으면: 문장 앞 50자를 그대로 keyword로 (대부분 0건 → 화면 "조건에 맞는 도서관이 없어요") [제안]
     */
    public static KeywordConditions fallback(String sentence, List<DistrictResponse> districts) {
        String district = null;
        int first = Integer.MAX_VALUE;
        for (DistrictResponse d : districts) {
            int at = indexOfDistrict(sentence, d.name());
            if (at >= 0 && at < first) {
                first = at;
                district = d.code();
            }
        }

        String keyword = null;
        for (String word : sentence.split("\\s+")) {
            int at = word.indexOf("도서관");
            if (at > 0) {                                    // 0이면 "도서관…"으로 시작 = 이름 부분이 없음
                keyword = word.substring(0, at + "도서관".length()).replaceAll("^[^0-9a-zA-Z가-힣]+", "");
                break;
            }
        }
        if (district == null && keyword == null) {
            keyword = cut(sentence, MAX_KEYWORD);
        }
        return new KeywordConditions(district, keyword);
    }

    /* ④의 summary: "마포구 도서관" / "'정독도서관' 검색" / "마포구 · '작은도서관' 검색" */
    public static String fallbackSummary(KeywordConditions c, Map<String, String> nameByCode) {
        String name = c.district() == null ? null : nameByCode.get(c.district());
        if (c.keyword() == null) {
            return name + " 도서관";
        }
        return (name == null ? "" : name + " · ") + "'" + c.keyword() + "' 검색";
    }

    // ---- 작은 도우미 ----

    /* 목록 값이 허용값 안인지 + 같은 값 하나로 + 허용값 순서로 (["FRI","MON","MON"] → ["MON","FRI"]) */
    private static List<String> sortedCodes(List<String> values, List<String> allowed, String field) {
        if (values == null) {
            return List.of();
        }
        Set<String> set = new LinkedHashSet<>();
        for (String v : values) {
            if (v == null || !allowed.contains(v)) {
                throw new IllegalArgumentException(field + " 허용값 밖: " + v);
            }
            set.add(v);
        }
        return allowed.stream().filter(set::contains).toList();
    }

    /* 요일 이름: 월~금 → "평일", 토·일 → "주말", 7일 → "매일", 하루 → "수요일", 여럿 → "월·수요일" */
    static String daysLabel(List<String> days) {
        if (days.isEmpty()) {
            return null;
        }
        Set<String> set = Set.copyOf(days);
        if (set.size() == 7) {
            return "매일";
        }
        if (set.equals(WEEKDAYS)) {
            return "평일";
        }
        if (set.equals(WEEKEND)) {
            return "주말";
        }
        List<String> names = days.stream().map(d -> DAY_NAMES.get(DAY_CODES.indexOf(d))).toList();
        return String.join("·", names) + "요일";
    }

    private static int indexOfDistrict(String sentence, String name) {
        int at = sentence.indexOf(name);
        String shortName = name.substring(0, name.length() - 1);        // "마포구" → "마포"
        if (at < 0 && shortName.length() >= 2) {
            at = sentence.indexOf(shortName);
        }
        return at;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }

    /* 앞 n글자. LIB-01이 length()로 50자를 세서 같은 방법으로. 이모지(자바 글자 2칸)가 반으로 잘리면 그 앞에서 자름 */
    private static String cut(String s, int n) {
        if (s.length() <= n) {
            return s;
        }
        int end = Character.isHighSurrogate(s.charAt(n - 1)) ? n - 1 : n;
        return s.substring(0, end).strip();
    }
}
