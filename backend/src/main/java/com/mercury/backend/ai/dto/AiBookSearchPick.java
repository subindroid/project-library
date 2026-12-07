package com.mercury.backend.ai.dto;

import java.util.List;

/*
 * [7.3] AI 책찾기에서 AI가 고른 책 한 권 (아직 진짜 있는 책인지 모름. ISBN은 카카오 확인에서)
 * kind = MATCH(잘 맞는 책) / SIMILAR(비슷한 책). JSON 모양에서 enum으로 막아 둠
 */
public record AiBookSearchPick(String title, String author, String kind, String reason) {

    /*
     * AI 답 전체 {"related":…, "books":[…]} (BookSearchPrompt.schema()와 같은 모양)
     * [BUG-13] related = 책을 찾는 글이면 true. 칸이 없으면(null) 예전처럼 true로 봐요
     */
    public record Answer(Boolean related, List<AiBookSearchPick> books) {

        public boolean unrelated() {
            return Boolean.FALSE.equals(related);
        }
    }

    /* 카카오 확인(7.1 BookMatcher)은 AiBookPick을 받아서 모양만 바꿔 넘겨요. 장르는 여기선 없음(null) */
    public AiBookPick toBookPick() {
        return new AiBookPick(title, author, null, reason);
    }
}
