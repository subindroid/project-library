package com.mercury.backend.external.seoul;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.mercury.backend.global.exception.BusinessException;

import tools.jackson.databind.json.JsonMapper;

/*
 * 1) 저장해 둔 실제 응답(작은도서관 5줄 샘플)으로 읽기 확인 → 네트워크·키 없이 돌아감
 * 2) 진짜 호출 → 저장소 맨 위 .env에 SEOUL_API_KEY가 있을 때만 (없으면 건너뜀). 키 값은 출력하지 않아요
 *    출력: list_total_count(폐관 포함 전체 줄 수)와 첫 줄 이름
 */
class SeoulOpenDataClientTest {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    @Test
    void 샘플_응답을_읽는다() throws IOException {
        SeoulOpenDataClient client = new SeoulOpenDataClient(jsonMapper, "test-key");

        SeoulLibraryPage page = client.parsePage(readSample("/samples/seoul_small_library.json"), SeoulLibraryService.SMALL);

        assertThat(page.totalCount()).isEqualTo(1157);
        assertThat(page.result().code()).isEqualTo("INFO-000");
        SeoulLibraryRow first = page.rows().get(0);
        assertThat(first.seqNo()).isEqualTo("2413");
        assertThat(first.districtCode()).isEqualTo("0008");
        assertThat(first.hoursRaw()).isEqualTo("휴관중");
        assertThat(first.lat()).startsWith("37.");      // XCNTS가 위도
    }

    @Test
    void 키_오류처럼_XML이_오면_실패() {
        SeoulOpenDataClient client = new SeoulOpenDataClient(jsonMapper, "test-key");
        String xml = "<RESULT><CODE>INFO-100</CODE><MESSAGE>인증키가 유효하지 않습니다.</MESSAGE></RESULT>";

        assertThatThrownBy(() -> client.parsePage(xml, SeoulLibraryService.SMALL))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void 진짜_서울_API_호출() {
        String key = readKeyFromDotEnv();
        assumeTrue(key != null && !key.isBlank(), "저장소 맨 위 .env에 SEOUL_API_KEY가 없어서 건너뜀");
        SeoulOpenDataClient client = new SeoulOpenDataClient(jsonMapper, key);

        List<SeoulLibraryRow> rows = client.fetchAll(SeoulLibraryService.PUBLIC);

        assertThat(rows).isNotEmpty();
        System.out.println("공공도서관 " + rows.size() + "줄, 첫 줄 이름: " + rows.get(0).name());
    }

    /*
     * .env에서 SEOUL_API_KEY 읽기. 테스트가 backend 폴더에서 돌면 ../.env, 저장소 맨 위에서 돌면 .env
     * (application.properties의 spring.config.import 두 경로와 같은 이유)
     */
    private static String readKeyFromDotEnv() {
        for (Path dotEnv : new Path[] {Path.of("..", ".env"), Path.of(".env")}) {
            if (!Files.exists(dotEnv)) {
                continue;
            }
            try {
                for (String line : Files.readAllLines(dotEnv, StandardCharsets.UTF_8)) {
                    if (line.startsWith("SEOUL_API_KEY=")) {
                        return line.substring("SEOUL_API_KEY=".length()).strip();
                    }
                }
            } catch (IOException e) {
                return null;
            }
        }
        return null;
    }

    private String readSample(String path) throws IOException {
        try (InputStream in = getClass().getResourceAsStream(path)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
