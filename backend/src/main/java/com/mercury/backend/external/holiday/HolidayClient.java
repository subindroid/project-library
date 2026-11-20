package com.mercury.backend.external.holiday;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/*
 * 한국천문연구원 특일 정보 getRestDeInfo (공공데이터포털)
 * <https://apis.data.go.kr/B090041/openapi/service/SpcdeInfoService/getRestDeInfo?solYear=2026&_type=json&numOfRows=200&ServiceKey=키>
 * - solYear만 넣으면 한 해가 한 번에 와요(11/2 확인)
 * - 오류 판별: response.header.resultCode가 "00"이 아니면 실패 (규칙 0-3)
 * - 모양이 흔들려요(규칙 9장 ⑥): 결과가 1건이면 item이 배열이 아니라 객체, 0건이면 items가 "" 일 수 있음
 *   → 그래서 정해진 record 대신 JsonNode(나무 모양)로 읽어요
 * - 키는 공공데이터포털 "디코딩(Decoding)" 키를 .env의 HOLIDAY_API_KEY에. RestClient가 주소용으로 바꿔 줘요
 */
@Slf4j
@Component
public class HolidayClient {

    private final RestClient restClient;
    private final JsonMapper jsonMapper;
    private final String apiKey;

    public HolidayClient(JsonMapper jsonMapper,
            @Value("${external.holiday.api-key:}") String apiKey,
            @Value("${external.holiday.base-url:<https://apis.data.go.kr/B090041/openapi/service/SpcdeInfoService>}") String baseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(10));
        factory.setReadTimeout(Duration.ofSeconds(60));
        this.restClient = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
        this.jsonMapper = jsonMapper;
        this.apiKey = apiKey;
    }

    /* 그 해의 특일 전부 (isHoliday N도 같이 옴, 거르는 건 sync 쪽 H2) */
    public List<HolidayItem> fetchYear(int year) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("특일 정보 키(external.holiday.api-key ← .env의 HOLIDAY_API_KEY)가 비어 있어요.");
        }
        String body;
        try {
            byte[] bytes = restClient.get()
                    .uri(b -> b.path("/getRestDeInfo")
                            .queryParam("solYear", year)
                            .queryParam("_type", "json")
                            .queryParam("numOfRows", 200)
                            .queryParam("ServiceKey", "{key}")
                            .build(apiKey))      // {key} 자리에 넣으면서 + / = 같은 글자를 주소용으로 바꿈
                    .retrieve()
                    .body(byte[].class);
            body = bytes == null ? "" : new String(bytes, StandardCharsets.UTF_8);
        } catch (RestClientException e) {
            log.warn("특일 정보 {}년 요청 실패: {}", year, e.getClass().getSimpleName());
            throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR);
        }
        return parse(body, year);
    }

    /* 응답 글자 → 목록. 네트워크 없이 테스트하려고 따로 뺐어요 */
    List<HolidayItem> parse(String body, int year) {
        JsonNode root;
        try {
            root = jsonMapper.readTree(body);
        } catch (JacksonException e) {
            log.warn("특일 정보 {}년 응답을 JSON으로 못 읽음(키 오류면 XML로 옴): {}", year, abbreviate(body));
            throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR);
        }
        JsonNode response = root.path("response");
        String resultCode = response.path("header").path("resultCode").asString("");
        if (!"00".equals(resultCode)) {
            log.warn("특일 정보 {}년 오류 응답: {}", year, abbreviate(body));
            throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR);
        }
        JsonNode item = response.path("body").path("items").path("item");   // items가 ""면 여기서 빈 노드
        List<HolidayItem> result = new ArrayList<>();
        if (item.isArray()) {
            item.forEach(n -> result.add(toItem(n)));
        } else if (item.isObject()) {                                       // 1건이면 객체로 옴
            result.add(toItem(item));
        }
        return result;
    }

    private static HolidayItem toItem(JsonNode n) {
        return new HolidayItem(n.path("locdate").asString(""), n.path("dateName").asString(""), n.path("isHoliday").asString(""));
    }

    private static String abbreviate(String body) {
        if (body == null) {
            return "null";
        }
        return body.length() > 300 ? body.substring(0, 300) + "…" : body;
    }
}