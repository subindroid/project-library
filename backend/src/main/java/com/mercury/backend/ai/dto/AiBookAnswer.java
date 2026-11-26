package com.mercury.backend.ai.dto;

import java.util.List;

/* [7.1] AI 답 전체 {"books":[…]} (RecommendPrompt.schema()와 같은 모양) */
public record AiBookAnswer(List<AiBookPick> books) {
}
