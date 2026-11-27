package com.mercury.backend.ai.dto;

import java.util.List;

/*
 * [7.2] API-AI-01 응답 data (API 목록 v2 2-7)
 *   AI 성공  : { mode: "AI", keywordReason: null, conditions: { days, from, to, quick, district, keyword }, summary }
 *   AI 실패  : { mode: "KEYWORD", keywordReason: "AI_FAILED", conditions: { district, keyword }, summary }
 * 화면은 conditions를 그대로 LIB-01(GET /api/libraries) 요청 값으로 써요. 검색은 서버가 하지 않아요(조건만)
 *
 * conditions 칸이 두 모양이라 "봉인된 인터페이스(sealed interface)"로 묶었어요
 *   → JSON으로 바꿀 때는 실제로 들어 있는 레코드(AiConditions 또는 KeywordConditions)의 칸만 나가요
 */
public record AiSearchResponse(Mode mode, KeywordReason keywordReason, Conditions conditions, String summary) {

    public enum Mode {
        AI, KEYWORD
    }

    public enum KeywordReason {
        AI_FAILED          // [11/12] 한도 초과(DAILY_LIMIT)는 없앰. 실패·시간 초과·허용값 밖 모두 이것
    }

    /* conditions 칸에 들어갈 수 있는 모양 2개 (permits = 이 둘만 허락) */
    public sealed interface Conditions permits AiConditions, KeywordConditions {
    }

    /* AI 성공. district = 구 코드("0011"), 없는 칸은 null, days·quick은 빈 목록 [] */
    public record AiConditions(List<String> days, String from, String to, List<String> quick, String district,
            String keyword) implements Conditions {
    }

    /* AI 실패 → 서버가 문장에서 직접 뽑은 구·이름 (추천 규칙 초안 7-3) */
    public record KeywordConditions(String district, String keyword) implements Conditions {
    }

    public static AiSearchResponse ai(AiConditions conditions, String summary) {
        return new AiSearchResponse(Mode.AI, null, conditions, summary);
    }

    public static AiSearchResponse keyword(KeywordConditions conditions, String summary) {
        return new AiSearchResponse(Mode.KEYWORD, KeywordReason.AI_FAILED, conditions, summary);
    }
}
