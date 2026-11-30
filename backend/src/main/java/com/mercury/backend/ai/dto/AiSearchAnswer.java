package com.mercury.backend.ai.dto;

import java.util.List;

/*
 * [7.2] 말로 검색에서 AI가 준 답 그대로 (SearchConditionPrompt.schema()와 같은 모양)
 * 없는 값은 빈 글자 "" / 빈 목록 [] 으로 와요 (strict 모드라 칸을 빼먹을 수 없어서, 프롬프트에서 그렇게 정함)
 * district = 구 "이름"("마포구"). 코드("0011")로 바꾸는 건 서버가 (SearchConditionRule)
 */
public record AiSearchAnswer(List<String> days, String from, String to, List<String> quick, String district,
        String keyword) {
}
