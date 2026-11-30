package com.mercury.backend.external.openai;

import java.time.Duration;

/*
 * [7.2] OpenAI 한 번 부를 때만 바꾸는 값 (null = application.properties 설정값 그대로)
 * timeout         답을 기다리는 최대 시간. 말로 검색 30초, AI 책찾기 22·32초처럼 기능마다 달라서
 * reasoningEffort 추론 정도 low / medium / high. 빨리 답해야 하는 말로 검색에서 시험해 보려고 [추정: 모델이 받는지 못 해 봄]
 */
public record ChatOptions(Duration timeout, String reasoningEffort) {

    public static final ChatOptions DEFAULT = new ChatOptions(null, null);
}
