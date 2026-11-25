package com.mercury.backend.library.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/* [6.5] 옆 구 표가 말이 되는지 (25개 구 전부, 자기 자신 없음, 양쪽으로 맞음) */
class DistrictAdjacencyTest {

    @Test
    void 구_25개가_다_있고_옆_구가_하나_이상() {
        assertThat(DistrictAdjacency.all()).hasSize(25);
        DistrictAdjacency.all().values().forEach(list -> assertThat(list).isNotEmpty());
    }

    @Test
    void A_옆에_B면_B_옆에도_A() {
        for (Map.Entry<String, List<String>> e : DistrictAdjacency.all().entrySet()) {
            for (String next : e.getValue()) {
                assertThat(DistrictAdjacency.of(next)).as(next + " 옆에 " + e.getKey()).contains(e.getKey());
                assertThat(next).isNotEqualTo(e.getKey());
            }
        }
    }

    @Test
    void 마포는_용산_서대문_은평() {
        assertThat(DistrictAdjacency.of("0011")).containsExactly("0012", "0014", "0016");
        assertThat(DistrictAdjacency.of("9999")).isEmpty();
    }
}
