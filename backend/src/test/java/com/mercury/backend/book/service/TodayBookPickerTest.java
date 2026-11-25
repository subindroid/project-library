package com.mercury.backend.book.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.random.RandomGenerator;

import org.junit.jupiter.api.Test;

/* [6.6] 오늘의 책 뽑기 규칙 (DB 없이) */
class TodayBookPickerTest {

    /* 늘 0번(맨 앞)을 고르는 가짜 랜덤 → 결과를 미리 알 수 있음 */
    private static final RandomGenerator FIRST = new RandomGenerator() {
        @Override
        public long nextLong() {
            return 0;
        }

        @Override
        public int nextInt(int bound) {
            return 0;
        }
    };

    @Test
    void 후보가_없으면_빈_값() {
        assertThat(TodayBookPicker.pick(List.of(), Set.of(), FIRST)).isEmpty();
    }

    @Test
    void 최근_7일에_나온_책은_뺀다() {
        assertThat(TodayBookPicker.pick(List.of("A", "B", "C"), Set.of("A", "B"), FIRST)).contains("C");
    }

    @Test
    void 다_빠지면_빼지_않고_전체에서() {
        assertThat(TodayBookPicker.pick(List.of("A", "B"), Set.of("A", "B"), FIRST)).contains("A");
    }

    @Test
    void 같은_책이_두_번_있어도_한_권으로() {
        // 진짜 랜덤으로 1,000번 뽑아도 후보 밖의 책은 안 나오고, A·B 둘 다 나옴
        RandomGenerator random = RandomGenerator.getDefault();
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            seen.add(TodayBookPicker.pick(List.of("A", "A", "A", "B"), Set.of(), random).orElseThrow());
        }
        assertThat(seen).containsExactlyInAnyOrder("A", "B");
    }
}
