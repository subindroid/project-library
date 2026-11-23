package com.mercury.backend.event.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/* 대상 나누기 (ERD 4-9) 줄마다 한 번씩 + 아무 줄에도 안 맞는 것. 빈 기대값 = Optional.empty() */
class TargetGroupRuleTest {

    @ParameterizedTest(name = "{0} → {1}")
    @CsvSource(delimiter = '|', value = {
            "초등 학부모 대상          | ADULT",    // ① 어린이 단어가 있어도 학부모가 먼저
            "어린이 및 성인             | BOTH",     // ②
            "초등학생 이상 관람가능      | CHILD",    // ③
            "유아(5~7세)               | CHILD",    // ③
            "성인, 청소년              | ADULT",    // ④
            "5세 이상                  | BOTH",     // ⑤ 7 이하
            "15세 이상 관람가           | ADULT",    // ⑤ 8 이상
            "누구나                    | BOTH",     // ⑥
            "누구나 (만 13세(중학생)이상) | BOTH",     // 괄호 때문에 ⑤ 모양이 아님 → ⑥
            "서울 시민                 | BOTH",     // ⑥
            "제한없음                  | BOTH",     // ⑥ [11/22 추가]
            "제한 없음                 | BOTH",     // ⑥ [11/22 추가] 첫 실제 수집에서 E14로 나온 값
            "가족                      | ''",       // 안 맞음 → E14 알림
    })
    void 규칙_순서대로_나눈다(String target, String expected) {
        if (expected.isEmpty()) {
            assertThat(TargetGroupRule.classify(target)).isEmpty();
        } else {
            assertThat(TargetGroupRule.classify(target)).contains(TargetGroup.valueOf(expected));
        }
    }

    @ParameterizedTest
    @CsvSource(value = {"''", "'   '"})
    void 빈_값은_비어_있다(String target) {
        assertThat(TargetGroupRule.classify(target)).isEmpty();
        assertThat(TargetGroupRule.classify(null)).isEmpty();
    }
}
