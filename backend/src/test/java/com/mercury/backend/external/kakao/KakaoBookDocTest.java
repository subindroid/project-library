package com.mercury.backend.external.kakao;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.json.JsonMapper;

/* [6.5] 카카오 ISBN 13자리 꺼내기 (규칙 B1) + 제목 검색 응답 읽기 */
class KakaoBookDocTest {

    private static KakaoBookDoc doc(String isbn) {
        return new KakaoBookDoc("t", List.of("a"), "p", null, null, isbn);
    }

    @Test
    void 열자리_열세자리가_같이_오면_열세자리() {
        assertThat(doc("8998441012 9788998441012").isbn13()).isEqualTo("9788998441012");
    }

    @Test
    void 열세자리만() {
        assertThat(doc(" 9788996991359").isbn13()).isEqualTo("9788996991359");
    }

    @Test
    void 열자리만_있으면_열세자리로_바꿈() {
        assertThat(doc("8998441012").isbn13()).isEqualTo("9788998441012");
        assertThat(doc("899699134X").isbn13()).startsWith("978899699134");
    }

    @Test
    void 전자책_코드나_빈칸이면_null() {
        assertThat(doc(" 480D160102530").isbn13()).isNull();
        assertThat(doc("").isbn13()).isNull();
        assertThat(doc(null).isbn13()).isNull();
    }

    @Test
    void 제목_검색_실제_응답_10권() throws IOException {
        // parse만 써서 하루 몫 세기(ApiUsageService)는 null ([7.4])
        KakaoBookClient client = new KakaoBookClient(JsonMapper.builder().build(), null, "test-key", "http://localhost");
        try (InputStream in = KakaoBookDocTest.class.getResourceAsStream("/samples/kakao_book_editions.json")) {
            List<KakaoBookDoc> docs = client.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            assertThat(docs).hasSize(10);
            assertThat(docs.get(1).isbn13()).isEqualTo("9788996991342");
        }
    }
}
