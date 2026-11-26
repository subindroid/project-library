package com.mercury.backend.ai.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.mercury.backend.ai.dto.AiBookPick;
import com.mercury.backend.external.kakao.KakaoBookDoc;

/* [7.1] AI가 고른 책 ↔ 카카오 결과 맞추기 (11/2 v3 테스트에서 나온 경우들) */
class BookMatchRuleTest {

    @Test
    void 부제가_붙은_카카오_제목도_맞음() {
        AiBookPick pick = pick("소년이 온다", "한강");
        List<KakaoBookDoc> docs = List.of(doc("소년이 온다 : 한강 장편소설", "한강", "9788936434120"));
        assertThat(BookMatchRule.pickBest(pick, docs)).map(KakaoBookDoc::isbn13).hasValue("9788936434120");
    }

    @Test
    void 괄호_권수_띄어쓰기는_빼고_비교() {
        assertThat(BookMatchRule.titleMatches("해리 포터와 마법사의 돌 1", "해리포터와 마법사의 돌")).isTrue();
        assertThat(BookMatchRule.titleMatches("아몬드", "아몬드 (반양장)")).isTrue();
        assertThat(BookMatchRule.normTitle("데미안 [양장본]")).isEqualTo("데미안");
    }

    @Test
    void 제목이_같아도_저자가_다르면_버림() {
        AiBookPick pick = pick("아몬드", "손원평");
        List<KakaoBookDoc> docs = List.of(doc("아몬드", "김철수", "9791111111111"));
        assertThat(BookMatchRule.pickBest(pick, docs)).isEmpty();
    }

    @Test
    void 저자는_이름_조각_하나만_맞아도_됨() {
        assertThat(BookMatchRule.authorMatches("J.K. 롤링", List.of("J. K. 롤링"))).isTrue();     // "롤링"
        assertThat(BookMatchRule.authorMatches("칼 세이건", List.of("칼 세이건"))).isTrue();
        assertThat(BookMatchRule.authorMatches("한", List.of("한강"))).isFalse();                // 1글자 조각은 안 씀
    }

    @Test
    void 세트_전자책_ISBN없는_결과는_건너뛰고_다음_것() {
        AiBookPick pick = pick("불편한 편의점", "김호연");
        List<KakaoBookDoc> docs = List.of(
                doc("불편한 편의점 1~2 세트", "김호연", "9791111111112"),
                doc("불편한 편의점", "김호연", "480D123456789"),          // 전자책 코드 → ISBN13 없음
                doc("불편한 편의점", "김호연", "9791161571188"));
        assertThat(BookMatchRule.pickBest(pick, docs)).map(KakaoBookDoc::isbn13).hasValue("9791161571188");
    }

    @Test
    void 여럿이_맞으면_제목이_딱_같은_것_다음_특별판이_아닌_것() {
        AiBookPick pick = pick("데미안", "헤르만 헤세");
        List<KakaoBookDoc> docs = List.of(
                doc("데미안 : 에밀 싱클레어의 젊은 날 이야기", "헤르만 헤세", "9788937460449"),
                doc("데미안 (리커버 특별판)", "헤르만 헤세", "9791111111113"),
                doc("데미안", "헤르만 헤세", "9791111111114"));
        // 괄호를 빼면 2·3번이 "데미안"으로 딱 같음 → 그중 특별판이 아닌 3번
        assertThat(BookMatchRule.pickBest(pick, docs)).map(KakaoBookDoc::isbn13).hasValue("9791111111114");
    }

    @Test
    void 너무_짧은_제목은_아무거나_맞지_않게() {
        assertThat(BookMatchRule.titleMatches("너", "너의 이름은")).isFalse();
        assertThat(BookMatchRule.titleMatches("", "아몬드")).isFalse();
    }

    static AiBookPick pick(String title, String author) {
        return new AiBookPick(title, author, "소설", "이유");
    }

    static KakaoBookDoc doc(String title, String author, String isbn) {
        return new KakaoBookDoc(title, List.of(author), "출판사", "https://img/1.jpg", "소개", isbn);
    }
}
