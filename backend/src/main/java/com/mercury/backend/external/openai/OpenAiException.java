package com.mercury.backend.external.openai;

/*
 * [7.1] OpenAI 호출 실패 (시간 초과, HTTP 오류, 거절, 잘림, 키 없음)
 * 부른 쪽(ai 패키지)이 받아서 503 AI_FAILED로 바꿔요. 메시지에는 키가 들어가지 않아요(키는 헤더에만 있어서)
 */
public class OpenAiException extends RuntimeException {

    public OpenAiException(String message) {
        super(message);
    }
}
