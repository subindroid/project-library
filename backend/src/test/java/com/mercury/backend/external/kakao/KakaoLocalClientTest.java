package com.mercury.backend.external.kakao;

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
 * [8.2] 카카오 로컬 주소 검색 응답 읽기 (ADM-18)
 * 샘플 /samples/kakao_local_address.json = 카카오 개발자 문서의 응답 모양대로 만든 것 [추정]
 * → 진짜 응답을 받으면 docs/data-samples/kakao/ 에 넣고 이 샘플을 바꿔 주세요
 */
class KakaoLocalClientTest {

    private final KakaoLocalClient client = new KakaoLocalClient(JsonMapper.builder().build(), null, "", "http://localhost");

    @Test
    void 좌표와_도로명_주소를_읽는다() throws IOException {
        try (InputStream in = KakaoLocalClientTest.class.getResourceAsStream("/samples/kakao_local_address.json")) {
            List<KakaoAddressDoc> docs = client.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));

            assertThat(docs).hasSize(1);
            assertThat(docs.get(0).y()).isEqualTo("37.563532");        // y = 위도
            assertThat(docs.get(0).x()).isEqualTo("126.908427");       // x = 경도
            assertThat(docs.get(0).roadAddressName()).isEqualTo("서울 마포구 성미산로 128");
        }
    }

    @Test
    void 영_건이면_빈_목록() {
        String body = """
                {"meta":{"total_count":0,"pageable_count":0,"is_end":true},"documents":[]}
                """;
        assertThat(client.parse(body)).isEmpty();
    }

    @Test
    void 도로명_주소가_없으면_null() {
        String body = """
                {"documents":[{"address_name":"서울 마포구 성산동","x":"126.9","y":"37.5","road_address":null}]}
                """;
        assertThat(client.parse(body).get(0).roadAddressName()).isNull();
    }

    @Test
    void 키가_없으면_부르지_않고_502() {
        assertThatThrownBy(() -> client.searchAddress("서울 마포구"))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void 읽을_수_없는_응답이면_502() {
        assertThatThrownBy(() -> client.parse("<html>"))
                .isInstanceOf(BusinessException.class);
    }
}
