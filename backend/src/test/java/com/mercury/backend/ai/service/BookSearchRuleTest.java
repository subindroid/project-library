package com.mercury.backend.ai.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.mercury.backend.ai.dto.AiBookSearchPick;
import com.mercury.backend.ai.service.BookMatcher.Verdict;
import com.mercury.backend.external.kakao.KakaoBookDoc;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;

/* [7.3] AI 책찾기 규칙 (static이라 스프링·카카오 없이. 카카오 결과는 손으로 만든 Verdict) */
class BookSearchRuleTest {

    @Test
    void mode는_PLOT_QUOTE만_아니면_400_field_mode() {
        assertThat(BookSearchRule.mode("QUOTE")).isEqualTo(BookSearchMode.QUOTE);
        for (String bad : new String[] {null, "plot", "MOOD"}) {
            assertThatThrownBy(() -> BookSearchRule.mode(bad)).isInstanceOfSatisfying(BusinessException.class, e -> {
                assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_INPUT);
                assertThat(e.getDetail()).isEqualTo(Map.of("field", "mode"));
            });
        }
    }

    @Test
    void text_빈칸은_400_field_text_이백일자는_SENTENCE_TOO_LONG() {
        assertThatThrownBy(() -> BookSearchRule.checkText(" ")).isInstanceOfSatisfying(BusinessException.class,
                e -> assertThat(e.getDetail()).isEqualTo(Map.of("field", "text")));
        assertThat(BookSearchRule.checkText("가".repeat(200))).hasSize(200);
        assertThatThrownBy(() -> BookSearchRule.checkText("가".repeat(201))).isInstanceOfSatisfying(
                BusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.SENTENCE_TOO_LONG));
    }

    @Test
    void 잘_맞는_책_3_비슷한_책_2_넘치면_버림() {
        List<AiBookSearchPick> picks = new ArrayList<>();
        List<Verdict> verdicts = new ArrayList<>();
        add(picks, verdicts, "S1", "SIMILAR", "9790000000011");   // SIMILAR가 먼저 와도
        add(picks, verdicts, "M1", "MATCH", "9790000000001");
        add(picks, verdicts, "M2", "MATCH", "9790000000002");
        add(picks, verdicts, "M3", "MATCH", "9790000000003");
        add(picks, verdicts, "M4", "MATCH", "9790000000004");     // 4번째 MATCH → 버림 (비슷한 책으로 안 옮김)
        add(picks, verdicts, "S2", "SIMILAR", "9790000000012");
        add(picks, verdicts, "S3", "SIMILAR", "9790000000013");   // 3번째 SIMILAR → 버림

        BookSearchRule.Split s = BookSearchRule.split(picks, verdicts);
        assertThat(titles(s.matches())).containsExactly("M1", "M2", "M3");
        assertThat(titles(s.similar())).containsExactly("S1", "S2");
    }

    @Test
    void 카카오에_없는_책과_겹치는_책은_빼고_적으면_있는_만큼만() {
        List<AiBookSearchPick> picks = new ArrayList<>();
        List<Verdict> verdicts = new ArrayList<>();
        add(picks, verdicts, "아몬드", "MATCH", "9788936434267");
        add(picks, verdicts, "없는책", "MATCH", null);                       // 카카오에 없음
        add(picks, verdicts, "아몬드 (양장)", "SIMILAR", "9788936438838");    // 다른 판 → 정리한 제목이 같아서 뺌
        add(picks, verdicts, "완득이", "SIMILAR", "9788936433673");

        BookSearchRule.Split s = BookSearchRule.split(picks, verdicts);
        assertThat(titles(s.matches())).containsExactly("아몬드");
        assertThat(titles(s.similar())).containsExactly("완득이");
    }

    /* isbn이 null이면 카카오에서 못 찾은 책 (Verdict.doc = null) */
    private static void add(List<AiBookSearchPick> picks, List<Verdict> verdicts, String title, String kind,
            String isbn) {
        AiBookSearchPick p = new AiBookSearchPick(title, "저자", kind, "이유");
        picks.add(p);
        KakaoBookDoc doc = isbn == null ? null
                : new KakaoBookDoc(title, List.of("저자"), "출판사", "", "", isbn);
        verdicts.add(new Verdict(p.toBookPick(), doc, doc == null ? "카카오에 없음" : null));
    }

    private static List<String> titles(List<Verdict> list) {
        return list.stream().map(v -> v.doc().title()).toList();
    }
}
