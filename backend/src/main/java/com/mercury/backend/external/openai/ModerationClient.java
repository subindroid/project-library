package com.mercury.backend.external.openai;

/*
 * [6.7] 사진 검사 (OpenAI Moderation). 인터페이스로 둔 이유: 서비스 테스트에서 진짜 OpenAI 대신 가짜를 끼우려고
 * (Mockito는 인터페이스만, 11/13 수빈 PC 규칙 / KakaoLoginClient와 같은 방식). 진짜는 OpenAiModerationClient
 */
public interface ModerationClient {

    /*
     * 사진 한 장 검사. mimeType = "image/jpeg" 등 (data URL 앞에 붙음)
     * 검사를 못 하면(키 없음·시간 초과·403·5xx·응답 못 읽음) BusinessException(EXTERNAL_API_ERROR) → 502
     */
    ModerationResult checkImage(byte[] image, String mimeType);
}
