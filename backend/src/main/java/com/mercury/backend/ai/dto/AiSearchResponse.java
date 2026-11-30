package com.mercury.backend.ai.dto;

import java.util.List;

/*
 * [7.2] API-AI-01 응답 data (API 목록 v2 2-7)
 *   { conditions: { days, from, to, quick, district, keyword }, summary }
 * 화면은 conditions를 그대로 LIB-01(GET /api/libraries) 요청 값으로 써요. 검색은 서버가 하지 않아요(조건만)
 *
 * [11/27 결정] AI가 실패하면 키워드 검색으로 넘기지 않고 503 AI_FAILED → 화면은 실패 화면
 *   그래서 예전의 mode(AI/KEYWORD)·keywordReason 칸은 없앴어요 (200이면 늘 AI 성공)
 */
public record AiSearchResponse(AiConditions conditions, String summary) {

    /* district = 구 코드("0011"), 없는 칸은 null, days·quick은 빈 목록 [] */
    public record AiConditions(List<String> days, String from, String to, List<String> quick, String district,
            String keyword) {
    }
}
