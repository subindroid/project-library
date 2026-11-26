package com.mercury.backend.ai.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;

import org.junit.jupiter.api.Test;

/* [7.1] 프롬프트 칸 채우기 */
class PromptTemplateTest {

    @Test
    void 칸을_값으로_바꾼다_같은_칸_두번도() {
        String out = PromptTemplate.fill("{{A}}권 / {{B}} / 다시 {{A}}권", Map.of("A", "8", "B", "소설"));
        assertThat(out).isEqualTo("8권 / 소설 / 다시 8권");
    }

    @Test
    void 값에_달러나_역슬래시가_있어도_그대로() {
        assertThat(PromptTemplate.fill("리뷰: {{R}}", Map.of("R", "$1 \\ 좋아요"))).isEqualTo("리뷰: $1 \\ 좋아요");
    }

    @Test
    void 못_채운_칸이_있으면_예외() {
        assertThatThrownBy(() -> PromptTemplate.fill("{{A}} {{MOOD}}", Map.of("A", "1")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("{{MOOD}}");
    }

    @Test
    void 없는_파일이면_예외() {
        assertThatThrownBy(() -> PromptTemplate.load("ai/없는파일.txt")).isInstanceOf(IllegalStateException.class);
    }
}
