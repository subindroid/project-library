package com.mercury.backend.sync.rule;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/*
 * [6.4] 정보나루 순위 한 줄 정리 (데이터 점검 규칙 6-2 P1·P4·P6). 예시는 docs/data-samples/d4l 실제 응답에서 가져옴
 */
class D4lBookRulesTest {

    @Test
    void P1_ISBN은_978_979로_시작하는_13자리만() {
        assertThat(D4lBookRules.validIsbn13("9791141602451")).isTrue();
        assertThat(D4lBookRules.validIsbn13(" 9788936448950 ")).isTrue();     // 앞뒤 공백은 봐줌
        assertThat(D4lBookRules.validIsbn13("8936448951")).isFalse();         // 10자리
        assertThat(D4lBookRules.validIsbn13("1234567890123")).isFalse();      // 978·979 아님
        assertThat(D4lBookRules.validIsbn13("")).isFalse();
        assertThat(D4lBookRules.validIsbn13(null)).isFalse();
    }

    @Test
    void P6_문자열_숫자를_숫자로() {
        assertThat(D4lBookRules.toInt("108")).isEqualTo(108);
        assertThat(D4lBookRules.toInt(" 1 ")).isEqualTo(1);
        assertThat(D4lBookRules.toInt("")).isNull();
        assertThat(D4lBookRules.toInt("1위")).isNull();
        assertThat(D4lBookRules.toYear("2025")).isEqualTo(2025);
        assertThat(D4lBookRules.toYear("")).isNull();
        assertThat(D4lBookRules.toYear("2025.")).isNull();
    }

    @Test
    void P4_제목은_공백콜론_앞만() {
        assertThat(D4lBookRules.cleanTitle("절창 :구병모 장편소설 ")).isEqualTo("절창");
        assertThat(D4lBookRules.cleanTitle("자몽살구클럽")).isEqualTo("자몽살구클럽");
        assertThat(D4lBookRules.cleanTitle("고양이 해결사 깜냥")).isEqualTo("고양이 해결사 깜냥");
    }

    @Test
    void P4_저자는_역할_글자를_빼고_쉼표로() {
        assertThat(D4lBookRules.cleanAuthors("지은이: 구병모")).isEqualTo("구병모");
        assertThat(D4lBookRules.cleanAuthors("한로로 (HANRORO) (지은이)")).isEqualTo("한로로 (HANRORO)");
        assertThat(D4lBookRules.cleanAuthors("홍민정 동화 ;김재희 그림")).isEqualTo("홍민정, 김재희");
        assertThat(D4lBookRules.cleanAuthors("지은이: 한강 ;옮긴이: 데버라 스미스")).isEqualTo("한강, 데버라 스미스");
        assertThat(D4lBookRules.cleanAuthors("")).isNull();
    }

    @Test
    void KDC_이름이_구분자뿐이면_null() {   // [6.6 6단계] 승은 #75: 세네카 등 " > "
        assertThat(D4lBookRules.cleanClassName(" > ")).isNull();
        assertThat(D4lBookRules.cleanClassName(" >  > ")).isNull();
        assertThat(D4lBookRules.cleanClassName("")).isNull();
        assertThat(D4lBookRules.cleanClassName(null)).isNull();
    }

    @Test
    void KDC_이름_빈_조각만_뺀다() {
        assertThat(D4lBookRules.cleanClassName("문학 > 한국문학 > 소설")).isEqualTo("문학 > 한국문학 > 소설");
        assertThat(D4lBookRules.cleanClassName("문학 >  > ")).isEqualTo("문학");
    }
}
