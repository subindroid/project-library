package com.mercury.backend.ai.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/* [7.3] 진짜 프롬프트 파일 3개를 읽어서 칸이 다 채워지는지 + JSON 모양 */
class BookSearchPromptTest {

    @Test
    void 줄거리_구절_system은_서로_다른_글이고_칸이_다_채워짐() {
        String plot = BookSearchPrompt.system(BookSearchMode.PLOT);
        String quote = BookSearchPrompt.system(BookSearchMode.QUOTE);
        assertThat(plot).contains("줄거리", "8권").doesNotContain("{{");
        assertThat(quote).contains("구절", "8권").doesNotContain("{{");
        assertThat(plot).isNotEqualTo(quote);
    }

    @Test
    void user에_사용자_글_그대로() {
        assertThat(BookSearchPrompt.user("비 오는 날 읽기 좋은 잔잔한 소설")).contains("비 오는 날 읽기 좋은 잔잔한 소설")
                .doesNotContain("{{");
    }

    @Test
    @SuppressWarnings("unchecked")
    void 모양_kind는_MATCH_SIMILAR만() {
        Map<String, Object> books = (Map<String, Object>) ((Map<String, Object>) BookSearchPrompt.schema()
                .get("properties")).get("books");
        Map<String, Object> book = (Map<String, Object>) books.get("items");
        Map<String, Object> kind = (Map<String, Object>) ((Map<String, Object>) book.get("properties")).get("kind");
        assertThat((List<String>) kind.get("enum")).containsExactly("MATCH", "SIMILAR");
        assertThat((List<String>) book.get("required")).containsExactly("title", "author", "kind", "reason");
    }
}
