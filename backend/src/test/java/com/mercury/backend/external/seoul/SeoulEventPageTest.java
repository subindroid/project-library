package com.mercury.backend.external.seoul;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import com.mercury.backend.global.exception.BusinessException;

import tools.jackson.databind.json.JsonMapper;

/* [6.1] 저장해 둔 문화행사 실제 응답(5줄, docs/data-samples/seoul/culturalEventInfo_ok.json 복사본) 읽기 */
class SeoulEventPageTest {

    private final SeoulOpenDataClient client = new SeoulOpenDataClient(JsonMapper.builder().build(), "test-key");

    @Test
    void 샘플_응답을_읽는다() throws IOException {
        SeoulEventPage page = client.parseEventPage(read("/samples/seoul_cultural_event.json"));

        assertThat(page.totalCount()).isEqualTo(19580);
        assertThat(page.rows()).hasSize(5);
        SeoulEventRow first = page.rows().get(0);
        assertThat(first.place()).isEqualTo("강동아트센터 대극장 한강");
        assertThat(first.lat()).startsWith("37.55");     // LAT = 위도
        assertThat(first.lng()).startsWith("127.15");    // LOT = 경도
        assertThat(first.startDate()).isEqualTo("2026-12-24 00:00:00.0");
        assertThat(first.homepage()).contains("cultcode=158770");
    }

    @Test
    void 오류_응답은_예외() {
        String noData = "{\"RESULT\":{\"CODE\":\"INFO-200\",\"MESSAGE\":\"해당하는 데이터가 없습니다.\"}}";
        assertThatThrownBy(() -> client.parseEventPage(noData)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> client.parseEventPage("<RESULT><CODE>INFO-100</CODE></RESULT>"))
                .isInstanceOf(BusinessException.class);
    }

    private String read(String path) throws IOException {
        try (InputStream in = getClass().getResourceAsStream(path)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
