package com.mercury.backend.ai.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/*
 * [7.3] AI 책찾기(AI-04)에 보낼 글 2개와 JSON 모양
 * 글 내용 = resources/ai/book-search-plot-system.txt (줄거리), book-search-quote-system.txt (구절),
 *           book-search-user.txt (승은 몫)
 *   system 칸: {{ASK_COUNT}}      user 칸: {{TEXT}}
 */
public final class BookSearchPrompt {

    static final String USER_FILE = "ai/book-search-user.txt";
    static final int ASK_COUNT = 8;              // AI-07 ② "AI에는 7~8권 요청"
    static final List<String> KINDS = List.of("MATCH", "SIMILAR");

    private BookSearchPrompt() {
    }

    public static String system(BookSearchMode mode) {
        return PromptTemplate.fill(PromptTemplate.load(mode.systemFile()),
                Map.of("ASK_COUNT", String.valueOf(ASK_COUNT)));
    }

    public static String user(String text) {
        return PromptTemplate.fill(PromptTemplate.load(USER_FILE), Map.of("TEXT", text));
    }

    /*
     * {"related":true/false, "books":[{"title","author","kind","reason"}]} (7.1 RecommendPrompt.schema에서 genre → kind)
     * [BUG-13] related = 책을 찾는 글인지 AI가 먼저 답하는 칸. 칸 순서대로 답을 쓰니까 books보다 앞에 둠
     *          false면 서버가 books를 버리고 빈 목록 (AiBookSearchService.askAi)
     */
    public static Map<String, Object> schema() {
        Map<String, Object> book = new LinkedHashMap<>();
        book.put("type", "object");
        book.put("properties", Map.of(
                "title", Map.of("type", "string"),
                "author", Map.of("type", "string"),
                "kind", Map.of("type", "string", "enum", KINDS),
                "reason", Map.of("type", "string")));
        book.put("required", List.of("title", "author", "kind", "reason"));
        book.put("additionalProperties", false);

        Map<String, Object> root = new LinkedHashMap<>();
        root.put("type", "object");
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("related", Map.of("type", "boolean"));
        props.put("books", Map.of("type", "array", "items", book));
        root.put("properties", props);
        root.put("required", List.of("related", "books"));
        root.put("additionalProperties", false);
        return root;
    }
}
