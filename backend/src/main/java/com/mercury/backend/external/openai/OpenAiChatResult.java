package com.mercury.backend.external.openai;

/*
 * [7.1] OpenAI 채팅 한 번의 결과
 * content          = AI가 쓴 JSON 글자 그대로 (우리가 준 JSON 모양대로. 읽는 건 부른 쪽이)
 * promptTokens     = 보낸 글자 양(토큰), completionTokens = AI가 쓴 양. 시간·비용 기록용 (11/2 분석: 시간 ≈ 쓴 양)
 * elapsedMillis    = 걸린 시간
 */
public record OpenAiChatResult(String content, int promptTokens, int completionTokens, long elapsedMillis) {
}
