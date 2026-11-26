package com.mercury.backend.ai.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.mercury.backend.genre.dto.GenreChoice;
import com.mercury.backend.readinglog.dto.ReadingHistoryItem;

/*
 * [7.1] 진짜 프롬프트 파일(resources/ai/*.txt)로 글을 만들어 봐요
 * 승은이 txt를 고친 뒤 이 테스트가 깨지면 = 코드가 못 채우는 칸이 생겼다는 뜻
 */
class RecommendPromptTest {

    private static final List<String> ALL = List.of("소설", "과학", "역사·여행");

    @Test
    void system에_권수와_장르_목록이_들어간다() {
        String s = RecommendPrompt.system(ALL);
        assertThat(s).contains("8권 중 1권까지").contains("소설, 과학, 역사·여행").doesNotContain("{{");
    }

    @Test
    void user에_마법사_값과_읽은_책이_들어간다() {
        GenreChoice choice = new GenreChoice(List.of("소설", "과학"), List.of("우주", "성장"), ALL);
        String u = RecommendPrompt.user(choice, "20대", "선택 안 함", List.of(
                new ReadingHistoryItem("9788936434267", "아몬드", "손원평", 5, "좋았어요\n두 번 읽음")));
        assertThat(u).contains("선호 장르: 소설, 과학")
                .contains("관심 키워드: 우주, 성장")
                .contains("연령대: 20대 / 성별: 선택 안 함")
                .contains("- 아몬드 / 손원평 / 별점 5 / 리뷰: 좋았어요 두 번 읽음")
                .contains("책 8권을 추천해 줘.")
                .doesNotContain("{{");
    }

    @Test
    void 읽은_책이_없으면_없음() {
        assertThat(RecommendPrompt.reads(List.of())).isEqualTo("(없음)");
    }

    @Test
    void 읽은_책은_20줄까지_리뷰는_100자까지_제목_없는_줄은_건너뜀() {
        List<ReadingHistoryItem> h = new ArrayList<>();
        h.add(new ReadingHistoryItem("1", null, null, 3, null));               // 책 줄 없음
        h.add(new ReadingHistoryItem("2", "긴리뷰책", null, 4, "가".repeat(150)));
        for (int i = 0; i < 30; i++) {
            h.add(new ReadingHistoryItem("x" + i, "책" + i, "저자", 3, null));
        }
        String reads = RecommendPrompt.reads(h);
        String[] lines = reads.split("\n");
        assertThat(lines).hasSize(20);
        assertThat(lines[0]).isEqualTo("- 긴리뷰책 / 저자 모름 / 별점 4 / 리뷰: " + "가".repeat(100) + "…");
    }

    @Test
    @SuppressWarnings("unchecked")
    void schema의_genre는_우리_장르만() {
        Map<String, Object> root = RecommendPrompt.schema(ALL);
        Map<String, Object> books = (Map<String, Object>) ((Map<String, Object>) root.get("properties")).get("books");
        Map<String, Object> item = (Map<String, Object>) books.get("items");
        Map<String, Object> genre = (Map<String, Object>) ((Map<String, Object>) item.get("properties")).get("genre");
        assertThat(genre.get("enum")).isEqualTo(ALL);
        assertThat(item.get("additionalProperties")).isEqualTo(false);
        assertThat((List<String>) item.get("required")).containsExactly("title", "author", "genre", "reason");
    }
}
