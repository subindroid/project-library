package com.mercury.backend.external.openai;

import java.util.List;

/*
 * [6.7] Moderation 검사 결과 (우리 쪽 이름으로 바꾼 것. OpenAI 칸 이름은 OpenAiModerationClient 안에서만)
 * flagged: 하나라도 걸렸나 (results[0].flagged)
 * flaggedCategories: 걸린 종류 이름들 (예: ["violence"]). 화면에는 안 보여 주고 서버 로그에만 (11/13 B 동의)
 */
public record ModerationResult(boolean flagged, List<String> flaggedCategories) {
}
