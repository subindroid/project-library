package com.mercury.backend.book.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

/*
 * [6.5] book.class_name (KDC 이름) 채우기
 * 이미 있는 책은 빈칸만 채우고(P5), 있는 값은 안 바꿔요
 */
class BookTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 23, 15, 0);

    @Test
    void 새_책은_KDC_이름까지_저장() {
        Book b = Book.fromD4l("9788936434120", "소년이 온다", "한강", "창비", 2014, "813.7", "문학 > 한국문학 > 소설", NOW);
        assertThat(b.getClassNo()).isEqualTo("813.7");
        assertThat(b.getKdcMain()).isEqualTo("8");
        assertThat(b.getClassName()).isEqualTo("문학 > 한국문학 > 소설");
    }

    @Test
    void 이름이_빈_책은_다음_수집_때_채워짐() {
        Book b = Book.fromD4l("9788936434120", "소년이 온다", "한강", "창비", 2014, "813.7", null, NOW);
        assertThat(b.fillMissing(2014, "813.7", "문학 > 한국문학 > 소설")).isTrue();
        assertThat(b.getClassName()).isEqualTo("문학 > 한국문학 > 소설");
    }

    @Test
    void 이미_있는_이름은_안_바꿈() {
        Book b = Book.fromD4l("9788936434120", "소년이 온다", "한강", "창비", 2014, "813.7", "문학 > 한국문학 > 소설", NOW);
        assertThat(b.fillMissing(2014, "813.7", "다른 이름")).isFalse();
        assertThat(b.getClassName()).isEqualTo("문학 > 한국문학 > 소설");
    }

    @Test
    void 이름이_100자를_넘으면_자름() {
        Book b = Book.fromD4l("9788936434120", "책", null, null, null, "813.7", "가".repeat(150), NOW);
        assertThat(b.getClassName()).hasSize(100);
    }
}
