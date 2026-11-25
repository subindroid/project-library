package com.mercury.backend.external.nlk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import com.mercury.backend.global.exception.BusinessException;

import tools.jackson.databind.json.JsonMapper;

/* [6.5] 국립중앙 소장 응답 읽기 (규칙 C7). 샘플은 docs/data-samples/nlk */
class NlkClientTest {

    private final NlkClient client = new NlkClient(JsonMapper.builder().build(), null, "test-key", "http://localhost");

    @Test
    void 종이책이_있으면_true() throws IOException {
        try (InputStream in = NlkClientTest.class.getResourceAsStream("/samples/nlk_search_offline_ok.json")) {
            assertThat(client.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8))).isTrue();
        }
    }

    @Test
    void 영_건이면_result_키가_없어도_false() {
        String body = """
                {"total":0,"kwd":"","pageNum":1,"pageSize":10,"category":"","sort":""}
                """;
        assertThat(client.parse(body)).isFalse();
    }

    @Test
    void 오류_코드면_실패() {
        String body = """
                {"errorCode":"011","errorMsg":"INVALID KEY:인증키값이 유효하지 않습니다."}
                """;
        assertThatThrownBy(() -> client.parse(body)).isInstanceOf(BusinessException.class);
    }
}
