package com.mercury.backend.readinglog.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;

import org.junit.jupiter.api.Test;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;

/* [6.6] 별점·리뷰 값 검사 (DB 없이) */
class ReadingLogRulesTest {

    @Test
    void 별점은_1부터_5까지() {
        assertThat(ReadingLogRules.checkRating(1)).isEqualTo(1);
        assertThat(ReadingLogRules.checkRating(5)).isEqualTo(5);
    }

    @Test
    void 별점이_없거나_범위_밖이면_rating_칸_오류() {
        for (Integer bad : new Integer[] { null, 0, 6, -1 }) {
            assertThatThrownBy(() -> ReadingLogRules.checkRating(bad))
                    .isInstanceOfSatisfying(BusinessException.class, e -> {
                        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_INPUT);
                        assertThat(e.getDetail()).isEqualTo(Map.of("field", "rating"));
                    });
        }
    }

    @Test
    void 빈_리뷰는_null() {
        assertThat(ReadingLogRules.normalizeReview(null)).isNull();
        assertThat(ReadingLogRules.normalizeReview("")).isNull();
        assertThat(ReadingLogRules.normalizeReview("   \n ")).isNull();
    }

    @Test
    void 리뷰_앞뒤_공백은_뗀다() {
        assertThat(ReadingLogRules.normalizeReview("  좋았어요 \n")).isEqualTo("좋았어요");
    }

    @Test
    void 리뷰_300자까지는_통과_301자는_오류() {
        assertThat(ReadingLogRules.normalizeReview("가".repeat(300))).hasSize(300);
        assertThatThrownBy(() -> ReadingLogRules.normalizeReview("가".repeat(301)))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getDetail()).isEqualTo(Map.of("field", "review")));
    }

    @Test
    void 이모지는_한_글자로_센다() {
        String emojis = "😀".repeat(300);                      // 자바 length()로는 600
        assertThat(emojis.length()).isEqualTo(600);
        assertThat(ReadingLogRules.normalizeReview(emojis)).isEqualTo(emojis);   // DB처럼 300글자 → 통과
    }

    // ----- [6.6 2단계] 목록 page·size, 평균 반올림 -----

    @Test
    void page_size를_안_보내면_0과_20() {
        assertThat(ReadingLogRules.checkPage(null)).isZero();
        assertThat(ReadingLogRules.checkSize(null)).isEqualTo(20);
    }

    @Test
    void size는_0부터_100까지() {
        assertThat(ReadingLogRules.checkSize(0)).isZero();
        assertThat(ReadingLogRules.checkSize(100)).isEqualTo(100);
        assertThatThrownBy(() -> ReadingLogRules.checkSize(101))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getDetail()).isEqualTo(Map.of("field", "size")));
        assertThatThrownBy(() -> ReadingLogRules.checkPage(-1))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getDetail()).isEqualTo(Map.of("field", "page")));
    }

    @Test
    void 평균은_소수_첫째_자리() {
        assertThat(ReadingLogRules.roundAverage(4.5833)).isEqualTo(4.6);
        assertThat(ReadingLogRules.roundAverage(4.0)).isEqualTo(4.0);
        assertThat(ReadingLogRules.roundAverage(null)).isNull();
    }
}
