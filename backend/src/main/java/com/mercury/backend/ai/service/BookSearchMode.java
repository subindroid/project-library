package com.mercury.backend.ai.service;

/*
 * [7.3] AI 책찾기 두 가지 (AI-07)
 * aiSeconds = OpenAI를 기다리는 최대 시간. 화면 실패 시간(줄거리 40초·구절 30초, AI-07 ⑨)에서
 *             카카오 확인 8초(BookMatcher.WAIT_SECONDS)를 뺀 값 [제안]
 */
public enum BookSearchMode {

    PLOT("ai/book-search-plot-system.txt", 32),      // 줄거리·분위기: 목표 25초, 40초 넘으면 실패
    QUOTE("ai/book-search-quote-system.txt", 22);    // 구절: 목표 15초, 30초 넘으면 실패

    private final String systemFile;
    private final int aiSeconds;

    BookSearchMode(String systemFile, int aiSeconds) {
        this.systemFile = systemFile;
        this.aiSeconds = aiSeconds;
    }

    public String systemFile() {
        return systemFile;
    }

    public int aiSeconds() {
        return aiSeconds;
    }
}
