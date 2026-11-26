package com.mercury.backend.book.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

/*
 * [6.5] book.class_name (KDC 이름) 채우기
 * 이미 있는 책은 빈칸만 채우고(P5), 있는 값은 안 바꿔요
 * [11/25] HTML 기호(&lt; 등)는 풀어서 저장 (#79 리뷰)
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

    // ── [11/25] HTML 기호 풀기 ──

    @Test
    void 카카오_소개의_HTML_기호를_풀어서_저장() {
        // docs/data-samples/kakao/book_search_mosun_total230.json 에 실제로 이렇게 옴
        Book b = Book.fromKakao("9788936434120", "A &amp; B", "한강", "창비", null,
                "&lt;&lt;천년의 사랑&gt;&gt; 이후 3년 만 &quot;신작&quot; &#39;소설&#39;", null, null, null, NOW);
        assertThat(b.getTitle()).isEqualTo("A & B");
        assertThat(b.getDescription()).isEqualTo("<<천년의 사랑>> 이후 3년 만 \"신작\" '소설'");
    }

    @Test
    void 정보나루_제목_저자_출판사_KDC_이름도_풀어서_저장() {
        Book b = Book.fromD4l("9788936434120", "&lt;급류&gt;", "정대건 &amp; 그림", "민음사&#40;주&#41;", 2022, "813.7",
                "문학 &gt; 한국문학 &gt; 소설", NOW);
        assertThat(b.getTitle()).isEqualTo("<급류>");
        assertThat(b.getAuthor()).isEqualTo("정대건 & 그림");
        assertThat(b.getPublisher()).isEqualTo("민음사(주)");
        assertThat(b.getClassName()).isEqualTo("문학 > 한국문학 > 소설");
    }

    @Test
    void 정보나루_상세_소개와_나중에_채우는_KDC_이름도_풂() {
        Book b = Book.fromD4l("9788936434120", "책", null, null, null, null, null, NOW);
        b.applyD4lDetail(2014, "813.7", "문학 &gt; 한국문학", "  &lt;b&gt;굵게&lt;/b&gt; 소개  ", NOW);
        assertThat(b.getClassName()).isEqualTo("문학 > 한국문학");
        assertThat(b.getDescription()).isEqualTo("<b>굵게</b> 소개");   // 태그는 글자로 남김 (화면도 글자로만 넣음)
    }

    @Test
    void 기호가_없거나_null이면_그대로() {
        assertThat(Book.text(null)).isNull();
        assertThat(Book.text("소년이 온다")).isEqualTo("소년이 온다");
        assertThat(Book.text("&amp;lt;")).isEqualTo("&lt;");   // 한 번만 풂 (두 번 바꾼 글자는 원래 그 글자였던 것)
    }

    @Test
    void nbsp는_보통_빈칸으로_바꾸고_앞뒤_공백도_지움() {
        // 실제 정보나루 소개에 &nbsp;가 섞여 옴 (수빈 PC DB 2권, 11/25)
        Book b = Book.fromD4l("9788936434120", "책&nbsp;제목", null, null, null, null, null, NOW);
        b.applyD4lDetail(null, null, null, "&nbsp;소개&nbsp;", NOW);
        assertThat(b.getTitle()).isEqualTo("책 제목");
        assertThat(b.getDescription()).isEqualTo("소개");
    }

    @Test
    void 풀고_나서_자름() {
        // 기호 상태(&amp; = 5자)로 자르면 300자 안에 덜 들어감 → 푼 뒤 글자 수로 자름
        Book b = Book.fromD4l("9788936434120", "&amp;".repeat(300), null, null, null, null, null, NOW);
        assertThat(b.getTitle()).isEqualTo("&".repeat(300));
    }
}
