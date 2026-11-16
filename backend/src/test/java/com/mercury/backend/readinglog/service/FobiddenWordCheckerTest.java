package com.mercury.backend.readinglog.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

/* 금칙어 비교 규칙 테스트 (DB 없이: containsAny에 단어 목록을 직접 넣음) */
class ForbiddenWordCheckerTest {

    private final List<String> words = List.of("관리자", "admin", "ㅅㅂ");

    @Test
    void 금칙어가_들어_있으면_걸린다() {
        assertThat(ForbiddenWordChecker.containsAny("도서관관리자", words)).isTrue();
    }

    @Test
    void 공백을_끼워도_걸린다() {
        assertThat(ForbiddenWordChecker.containsAny("관 리  자", words)).isTrue();
    }

    @Test
    void 영어는_대소문자_상관없이_걸린다() {
        assertThat(ForbiddenWordChecker.containsAny("ADMIN123", words)).isTrue();
    }

    @Test
    void 금칙어가_없으면_통과() {
        assertThat(ForbiddenWordChecker.containsAny("책읽는호롱이", words)).isFalse();
    }
}