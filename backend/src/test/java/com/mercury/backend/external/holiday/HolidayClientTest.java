package com.mercury.backend.external.holiday;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.mercury.backend.global.exception.BusinessException;

import tools.jackson.databind.json.JsonMapper;

/*
 * [6.4] 특일 정보 응답 읽기 (규칙 6-5, 9장 ⑥). 네트워크 없이 글자만 넣어 봐요
 * 1건일 때 item이 객체, 0건일 때 items가 ""인 모양은 [추정] (실제 2027 응답은 아직 못 봄)
 */
class HolidayClientTest {

    private final HolidayClient client = new HolidayClient(JsonMapper.builder().build(), "test-key", "http://localhost");

    @Test
    void 실제_2026_응답_22건() throws IOException {
        List<HolidayItem> items = client.parse(read("/samples/holiday_2026.json"), 2026);
        assertThat(items).hasSize(22);
        assertThat(items.get(0)).isEqualTo(new HolidayItem("20260101", "1월1일", "Y"));
    }

    @Test
    void 한_건이면_item이_객체로_와도_읽는다() {
        String body = """
                {"response":{"header":{"resultCode":"00","resultMsg":"NORMAL SERVICE."},
                 "body":{"items":{"item":{"dateKind":"01","dateName":"신정","isHoliday":"Y","locdate":20270101,"seq":1}},
                 "numOfRows":200,"pageNo":1,"totalCount":1}}}
                """;
        assertThat(client.parse(body, 2027)).containsExactly(new HolidayItem("20270101", "신정", "Y"));
    }

    @Test
    void 영_건이면_items가_빈_글자여도_빈_목록() {
        String body = """
                {"response":{"header":{"resultCode":"00","resultMsg":"NORMAL SERVICE."},
                 "body":{"items":"","numOfRows":200,"pageNo":1,"totalCount":0}}}
                """;
        assertThat(client.parse(body, 2027)).isEmpty();
    }

    @Test
    void 오류_코드나_XML이면_실패() {
        String error = """
                {"response":{"header":{"resultCode":"30","resultMsg":"SERVICE_KEY_IS_NOT_REGISTERED_ERROR"}}}
                """;
        assertThatThrownBy(() -> client.parse(error, 2026)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> client.parse("<OpenAPI_ServiceResponse>…</OpenAPI_ServiceResponse>", 2026))
                .isInstanceOf(BusinessException.class);
    }

    private static String read(String path) throws IOException {
        try (InputStream in = HolidayClientTest.class.getResourceAsStream(path)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
