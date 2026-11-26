package com.mercury.backend.ai.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.mercury.backend.genre.dto.GenreChoice;
import com.mercury.backend.readinglog.dto.ReadingHistoryItem;

/*
 * [7.1] AI 추천(AI-02)에 보낼 글 2개(system·user)와 JSON 모양(schema) 만들기
 * 글 내용 = resources/ai/recommend-system.txt, recommend-user.txt (승은 몫)
 * 이 클래스 = 칸에 넣을 값만 만들어요 (수빈 몫). 칸 이름이 바뀌면 둘이 같이 고쳐요
 *
 *   system 칸: {{ASK_COUNT}} {{ALL_GENRES}}
 *   user 칸  : {{GENRES}} {{KEYWORDS}} {{AGE}} {{GENDER}} {{READS}} {{ASK_COUNT}}
 */
public final class RecommendPrompt {

    static final String SYSTEM_FILE = "ai/recommend-system.txt";
    static final String USER_FILE = "ai/recommend-user.txt";
    static final int ASK_COUNT = 8;             // AI에게 받을 권수 (AI-05 "7~8권", v3 테스트 8)
    static final int MAX_READS = 20;            // [제안] 프롬프트에 넣을 독서 기록 최대 (최근부터). 빼는 건 전체로
    static final int MAX_REVIEW = 100;          // [제안] 리뷰는 앞 100자만 (길면 AI 시간·돈↑)

    private RecommendPrompt() {
    }

    public static String system(List<String> allGenres) {
        return PromptTemplate.fill(PromptTemplate.load(SYSTEM_FILE), Map.of(
                "ASK_COUNT", String.valueOf(ASK_COUNT),
                "ALL_GENRES", String.join(", ", allGenres)));
    }

    public static String user(GenreChoice choice, String ageLabel, String genderLabel,
            List<ReadingHistoryItem> history) {
        return PromptTemplate.fill(PromptTemplate.load(USER_FILE), Map.of(
                "GENRES", String.join(", ", choice.chosenGenres()),
                "KEYWORDS", String.join(", ", choice.keywords()),
                "AGE", ageLabel,
                "GENDER", genderLabel,
                "READS", reads(history),
                "ASK_COUNT", String.valueOf(ASK_COUNT)));
    }

    /* 읽은 책 줄: "- 제목 / 저자 / 별점 5 / 리뷰: …" (v3 테스트와 같은 모양). 없으면 "(없음)" */
    static String reads(List<ReadingHistoryItem> history) {
        List<String> lines = new ArrayList<>();
        for (ReadingHistoryItem h : history) {
            if (lines.size() >= MAX_READS) {
                break;
            }
            if (h.title() == null) {
                continue;                                   // 책 줄이 없으면 건너뜀 (ReadingHistoryItem 설명)
            }
            StringBuilder line = new StringBuilder("- ").append(h.title());
            line.append(" / ").append(h.author() == null ? "저자 모름" : h.author());
            line.append(" / 별점 ").append(h.rating());
            if (h.review() != null && !h.review().isBlank()) {
                String review = h.review().strip().replaceAll("\\s+", " ");   // 줄바꿈 → 한 칸 (한 책 = 한 줄)
                if (review.length() > MAX_REVIEW) {
                    review = review.substring(0, MAX_REVIEW) + "…";
                }
                line.append(" / 리뷰: ").append(review);
            }
            lines.add(line.toString());
        }
        return lines.isEmpty() ? "(없음)" : String.join("\n", lines);
    }

    /*
     * AI 답 모양 {"books":[{"title","author","genre","reason"}]} (strict 모드 규칙: 모든 칸 required, 다른 칸 금지)
     * genre는 enum = 우리 장르 이름만 → 화면 장르 번갈아 고르기가 글자 비교로 돼요
     */
    public static Map<String, Object> schema(List<String> allGenres) {
        Map<String, Object> book = new LinkedHashMap<>();
        book.put("type", "object");
        book.put("properties", Map.of(
                "title", Map.of("type", "string"),
                "author", Map.of("type", "string"),
                "genre", Map.of("type", "string", "enum", allGenres),
                "reason", Map.of("type", "string")));
        book.put("required", List.of("title", "author", "genre", "reason"));
        book.put("additionalProperties", false);

        Map<String, Object> root = new LinkedHashMap<>();
        root.put("type", "object");
        root.put("properties", Map.of("books", Map.of("type", "array", "items", book)));
        root.put("required", List.of("books"));
        root.put("additionalProperties", false);
        return root;
    }
}
