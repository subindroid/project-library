package com.mercury.backend.ai.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;

import org.junit.jupiter.api.Test;

import com.mercury.backend.ai.dto.AiBookPick;
import com.mercury.backend.ai.service.BookMatcher.Verdict;
import com.mercury.backend.book.domain.Book;
import com.mercury.backend.external.kakao.KakaoBookDoc;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;

/* [7.1] 화면 5권 고르기 규칙 (DB·외부 API 없이) */
class AiPickRuleTest {

    private static final Set<String> NONE = Set.of();

    @Test
    void 성별_연령대는_한국어로_모르는_값이나_빈값은_400() {
        assertThat(AiPickRule.genderLabel("NONE")).isEqualTo("선택 안 함");
        assertThat(AiPickRule.ageLabel("FIFTIES_PLUS")).isEqualTo("50대 이상");
        assertInvalid(() -> AiPickRule.genderLabel("ALL"), "gender");       // ALL은 인기 순위 전용
        assertInvalid(() -> AiPickRule.ageLabel(null), "ageGroup");
    }

    @Test
    void 고른_장르를_번갈아_한권씩() {
        List<Verdict> passed = List.of(
                v("소설1", "소설", "9780000000011"), v("소설2", "소설", "9780000000012"),
                v("소설3", "소설", "9780000000013"), v("과학1", "과학", "9780000000021"),
                v("과학2", "과학", "9780000000022"), v("소설4", "소설", "9780000000014"));
        assertThat(titles(AiPickRule.chooseAi(passed, List.of("과학", "소설"), NONE, NONE)))
                .containsExactly("과학1", "소설1", "과학2", "소설2", "소설3");    // 고른 순서(과학 먼저) 번갈아
    }

    @Test
    void 장르_밖_책은_자리가_남을_때만_마지막에() {
        List<Verdict> passed = List.of(v("밖", "역사·여행", "9780000000031"), v("소설1", "소설", "9780000000011"));
        assertThat(titles(AiPickRule.chooseAi(passed, List.of("소설"), NONE, NONE))).containsExactly("소설1", "밖");
    }

    @Test
    void 읽은_책_ISBN_또는_제목이_같으면_빼고_같은_ISBN은_한번() {
        List<Verdict> passed = List.of(
                v("아몬드", "소설", "9788936434267"),                       // 읽은 ISBN
                v("불편한 편의점 (리커버)", "소설", "9780000000099"),        // 제목 정리하면 읽은 책
                v("소년이 온다", "소설", "9788936434120"),
                v("소년이 온다", "소설", "9788936434120"));                 // 같은 ISBN 두 번
        List<Verdict> out = AiPickRule.chooseAi(passed, List.of("소설"),
                Set.of("9788936434267"), Set.of(BookMatchRule.normTitle("불편한 편의점")));
        assertThat(titles(out)).containsExactly("소년이 온다");
    }

    @Test
    void 인기_채우기는_제외하고_랜덤_씨앗이_같으면_결과도_같다() {
        List<Book> popular = List.of(book("9780000000001", "가"), book("9780000000002", "나"),
                book("9780000000003", "다"), book("9780000000004", "라"), book("9780000000005", "가"));
        List<Book> a = AiPickRule.fillPopular(popular, Set.of("9780000000002"), Set.of("다"), 5,
                new SplittableRandom(1));
        List<Book> b = AiPickRule.fillPopular(popular, Set.of("9780000000002"), Set.of("다"), 5,
                new SplittableRandom(1));
        assertThat(a).isEqualTo(b);
        assertThat(a).extracting(Book::getTitle).containsExactlyInAnyOrder("가", "라");  // "가" 두 판은 한 번만
        assertThat(AiPickRule.fillPopular(popular, NONE, NONE, 0, new SplittableRandom(1))).isEmpty();
    }

    private static Verdict v(String title, String genre, String isbn13) {
        KakaoBookDoc doc = new KakaoBookDoc(title, List.of("저자"), "출판사", null, null, isbn13);
        return new Verdict(new AiBookPick(title, "저자", genre, "이유"), doc, null);
    }

    private static Book book(String isbn13, String title) {
        return Book.fromKakao(isbn13, title, "저자", "출판사", null, null, null, null, null,
                LocalDateTime.of(2026, 11, 25, 10, 0));
    }

    private static List<String> titles(List<Verdict> verdicts) {
        return verdicts.stream().map(x -> x.pick().title()).toList();
    }

    private static void assertInvalid(Runnable call, String field) {
        assertThatThrownBy(call::run).isInstanceOfSatisfying(BusinessException.class, e -> {
            assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_INPUT);
            assertThat(e.getDetail()).isEqualTo(java.util.Map.of("field", field));
        });
    }
}
