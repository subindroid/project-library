package com.mercury.backend.external.d4l;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.mercury.backend.global.exception.BusinessException;

import tools.jackson.databind.json.JsonMapper;

/*
 * [6.5] 정보나루 책 상세(srchDtlList)·소장(libSrchByBook) 응답 읽기. 네트워크 없이 글자만 넣어 봐요
 * 하루 몫 세기(ApiUsageService)는 parse에서 안 쓰니까 null
 */
class D4lClientTest {

    private final D4lClient client = new D4lClient(JsonMapper.builder().build(), null, "test-key", "http://localhost");

    @Test
    void 책_상세_실제_응답() throws IOException {
        Optional<D4lBookDetail> d = client.parseBookDetail(read("/samples/d4l_srchDtlList_ok.json"));
        assertThat(d).isPresent();
        assertThat(d.get().classNo()).isEqualTo("813.62");
        assertThat(d.get().className()).isEqualTo("문학 > 한국문학 > 소설");
        assertThat(d.get().publicationYear()).isEqualTo("2013");
        assertThat(d.get().description()).startsWith("작가 양귀자가");
    }

    @Test
    void 정보나루에_없는_책이면_빈_값_실패_아님() {
        String body = """
                {"response":{"errCode":"isbnMpngErr","error":"ISBN에 해당하는 도서가 없습니다."}}
                """;
        assertThat(client.parseBookDetail(body)).isEmpty();
    }

    @Test
    void 키_오류면_실패() {
        String body = """
                {"response":{"errCode":"authErr","error":"인증정보가 일치하지 않습니다."}}
                """;
        assertThatThrownBy(() -> client.parseBookDetail(body)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> client.parseHoldingLibCodes(body)).isInstanceOf(BusinessException.class);
    }

    @Test
    void 소장_실제_응답_12곳() throws IOException {
        List<String> codes = client.parseHoldingLibCodes(read("/samples/d4l_libSrchByBook_ok.json"));
        assertThat(codes).hasSize(12).contains("111453", "111065");
    }

    @Test
    void 소장_0곳이면_빈_목록() {
        String body = """
                {"response":{"numFound":0,"resultNum":0,"libs":[]}}
                """;
        assertThat(client.parseHoldingLibCodes(body)).isEmpty();
    }

    @Test
    void ISBN_자리수_오류도_실패() {
        String body = """
                {"response":{"errCode":"isbnLengthErr","error":"ISBN을 확인해 주시기 바랍니다."}}
                """;
        assertThatThrownBy(() -> client.parseHoldingLibCodes(body)).isInstanceOf(BusinessException.class);
    }

    private static String read(String path) throws IOException {
        try (InputStream in = D4lClientTest.class.getResourceAsStream(path)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
