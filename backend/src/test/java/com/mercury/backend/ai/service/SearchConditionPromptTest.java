package com.mercury.backend.ai.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/*
 * [7.2] 진짜 프롬프트 파일(resources/ai/search-conditions-*.txt)을 읽어서 칸이 다 채워지는지
 * 승은이 txt에 새 칸을 적고 자바를 안 고치면 여기서 먼저 실패해요 (PromptTemplate.fill)
 */
class SearchConditionPromptTest {

    @Test
    void system_칸에_오늘_요일_시각_구_이름() {
        String s = SearchConditionPrompt.system(LocalDateTime.of(2026, 11, 28, 14, 5), List.of("마포구", "종로구"));
        assertThat(s).contains("2026-11-28 토요일", "14:05", "마포구, 종로구").doesNotContain("{{");
    }

    @Test
    void user_칸에_문장_그대로() {
        assertThat(SearchConditionPrompt.user("주말에 여는 $1 도서관")).contains("주말에 여는 $1 도서관")
                .doesNotContain("{{");
    }

    @Test
    @SuppressWarnings("unchecked")
    void 모양은_6칸_전부_필수_구는_이름과_빈칸만() {
        Map<String, Object> schema = SearchConditionPrompt.schema(List.of("마포구", "종로구"));
        assertThat((List<String>) schema.get("required"))
                .containsExactly("days", "from", "to", "quick", "district", "keyword");
        assertThat(schema.get("additionalProperties")).isEqualTo(false);
        Map<String, Object> district = (Map<String, Object>) ((Map<String, Object>) schema.get("properties"))
                .get("district");
        assertThat((List<String>) district.get("enum")).containsExactly("마포구", "종로구", "");
    }
}
