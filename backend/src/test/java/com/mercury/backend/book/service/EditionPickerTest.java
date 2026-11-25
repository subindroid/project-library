package com.mercury.backend.book.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.mercury.backend.external.kakao.KakaoBookDoc;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/* [6.5] 다른 판 고르기 (규칙 B9). 실제 카카오 응답 "미움받을 용기" 10권으로 */
class EditionPickerTest {

    private static final String MAIN = "9788996991342";      // 미움받을 용기 (기시미 이치로, 고가 후미타케)
    private static final String AUTHOR = "기시미 이치로, 고가 후미타케";

    private static List<KakaoBookDoc> sample() throws IOException {
        JsonMapper mapper = JsonMapper.builder().build();
        try (InputStream in = EditionPickerTest.class.getResourceAsStream("/samples/kakao_book_editions.json")) {
            JsonNode root = mapper.readTree(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            List<KakaoBookDoc> docs = new ArrayList<>();
            root.get("documents").forEach(n -> docs.add(mapper.treeToValue(n, KakaoBookDoc.class)));
            return docs;
        }
    }

    private static KakaoBookDoc doc(String title, String author, String isbn) {
        return new KakaoBookDoc(title, List.of(author), "p", null, null, isbn);
    }

    @Test
    void 실제_응답에서_대표_빼고_먼저_나온_같은_책() throws IOException {
        // 1번째 "미움받을 용기(200만 부 기념 스페셜 에디션)" = 괄호 빼면 같은 제목 + 같은 저자 → 이것
        assertThat(EditionPicker.pick(MAIN, "미움받을 용기", AUTHOR, sample())).hasValue("9791168340770");
    }

    @Test
    void 합본_세트_전자책_다른_저자는_뺌() {
        List<KakaoBookDoc> docs = List.of(
                doc("미움받을 용기(특별 합본호)", "기시미 이치로", "8996991341 9791186560655"),
                doc("미움받을 용기 세트", "기시미 이치로", "9791168341951"),
                doc("미움받을 용기(epub3.0)", "기시미 이치로", " 480D160102530"),
                doc("미움받을 용기", "이재헌", " 9791175460041"));
        assertThat(EditionPicker.pick(MAIN, "미움받을 용기", "기시미 이치로", docs)).isEmpty();
    }

    @Test
    void 대표_자신은_안_고름() {
        List<KakaoBookDoc> docs = List.of(doc("모순", "양귀자", "8998441012 9788998441012"));
        assertThat(EditionPicker.pick("9788998441012", "모순", "양귀자", docs)).isEmpty();
    }

    @Test
    void 제목_정리() {
        assertThat(EditionPicker.normalizeTitle("미움받을 용기(200만 부 기념)")).isEqualTo("미움받을용기");
        assertThat(EditionPicker.normalizeTitle("[큰글자] 소년이 온다")).isEqualTo("소년이온다");
        assertThat(EditionPicker.normalizeTitleForSearch("미움받을 용기(특별판)")).isEqualTo("미움받을 용기");
    }
}
