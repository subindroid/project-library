package com.mercury.backend.ai.service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/*
 * [7.2] 말로 검색(AI-01)에 보낼 글 2개(system·user)와 JSON 모양(schema)
 * 글 내용 = resources/ai/search-conditions-system.txt, search-conditions-user.txt (승은 몫, 7.1과 같은 나눔)
 * 이 클래스 = 칸에 넣을 값만 (수빈 몫)
 *
 *   system 칸: {{TODAY}} "2026-11-28 토요일"  {{NOW}} "14:05"  {{DISTRICTS}} "강남구, 강동구, …"
 *   user 칸  : {{SENTENCE}}
 */
public final class SearchConditionPrompt {

    static final String SYSTEM_FILE = "ai/search-conditions-system.txt";
    static final String USER_FILE = "ai/search-conditions-user.txt";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private SearchConditionPrompt() {
    }

    /* now = 서울 지금 시각 ("내일"·"지금"을 AI가 계산하려면 오늘 날짜·요일이 있어야 해요, 7-4 20번) */
    public static String system(LocalDateTime now, List<String> districtNames) {
        String today = now.format(DATE) + " " + now.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.KOREAN);
        return PromptTemplate.fill(PromptTemplate.load(SYSTEM_FILE), Map.of(
                "TODAY", today,
                "NOW", now.format(TIME),
                "DISTRICTS", String.join(", ", districtNames)));
    }

    public static String user(String sentence) {
        return PromptTemplate.fill(PromptTemplate.load(USER_FILE), Map.of("SENTENCE", sentence));
    }

    /*
     * AI 답 모양 (strict: 모든 칸 required, 다른 칸 금지)
     *   days  = 요일 코드 목록, quick = OPEN_NOW·NIGHT 목록 (enum이라 다른 글자는 못 씀)
     *   district = 구 이름 25개 + "" (enum), from·to·keyword = 아무 글자 → 서버가 검사 (SearchConditionRule)
     */
    public static Map<String, Object> schema(List<String> districtNames) {
        List<String> districtValues = new ArrayList<>(districtNames);
        districtValues.add("");                                       // 구가 없을 때

        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("days", Map.of("type", "array",
                "items", Map.of("type", "string", "enum", SearchConditionRule.DAY_CODES)));
        properties.put("from", Map.of("type", "string"));
        properties.put("to", Map.of("type", "string"));
        properties.put("quick", Map.of("type", "array",
                "items", Map.of("type", "string", "enum", SearchConditionRule.QUICK_CODES)));
        properties.put("district", Map.of("type", "string", "enum", districtValues));
        properties.put("keyword", Map.of("type", "string"));

        Map<String, Object> root = new LinkedHashMap<>();
        root.put("type", "object");
        root.put("properties", properties);
        root.put("required", List.copyOf(properties.keySet()));      // 6칸 전부
        root.put("additionalProperties", false);
        return root;
    }
}
