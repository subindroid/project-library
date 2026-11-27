package com.mercury.backend.ai.dto;

/*
 * [7.2] API-AI-01 요청 { "sentence": "퇴근하고 평일 저녁에 갈 수 있는 마포 도서관" }
 * 검사(비었나·200자)는 SearchConditionRule.checkSentence에서
 */
public record AiSearchRequest(String sentence) {
}
