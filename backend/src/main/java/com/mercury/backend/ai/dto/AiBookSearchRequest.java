package com.mercury.backend.ai.dto;

/*
 * [7.3] API-AI-04 요청 { "mode": "PLOT", "text": "주인공이 감정을 잘 못 느끼는 소년인데…" }
 * mode = PLOT(줄거리·분위기) / QUOTE(구절). enum 대신 String인 까닭: 틀린 값이면 우리 규칙대로
 *   400 INVALID_INPUT {field: mode}를 주려고 (AiRecommendRequest의 gender와 같은 이유)
 */
public record AiBookSearchRequest(String mode, String text) {
}
