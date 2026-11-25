package com.mercury.backend.external.nlk;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.mercury.backend.external.d4l.D4lClient;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.usage.domain.ApiName;
import com.mercury.backend.usage.service.ApiUsageService;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/*
 * [6.5] 국립중앙도서관 소장자료 검색 (규칙 C7, API 조사 v4 5-1)
 * GET https://www.nl.go.kr/NL/search/openApi/search.do?key=키&detailSearch=true&isbnOp=isbn&isbnCode=ISBN&apiType=json&systemType=오프라인자료
 * - systemType=오프라인자료 → 종이책만 (오디오북 등 온라인 자료 빠짐). total > 0 이면 소장
 * - 0건이면 result 키가 아예 없음. 오류도 HTTP 200 + 맨 위 errorCode (011 = 키 틀림)
 * - 키가 주소에 들어가서 실패 로그에 예외 전체를 안 찍어요 (NFR-01)
 */
@Slf4j
@Component
public class NlkClient {

    static final String DEFAULT_BASE_URL = "https://www.nl.go.kr";

    private final RestClient restClient;
    private final JsonMapper jsonMapper;
    private final String apiKey;
    private final ApiUsageService apiUsageService;

    @Autowired
    public NlkClient(JsonMapper jsonMapper, ApiUsageService apiUsageService,
            @Value("${external.nlk.api-key:}") String apiKey,
            @Value("${external.nlk.base-url:" + DEFAULT_BASE_URL + "}") String baseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(10));
        this.restClient = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
        this.jsonMapper = jsonMapper;
        this.apiKey = apiKey;
        this.apiUsageService = apiUsageService;
    }

    public boolean hasKey() {
        return apiKey != null && !apiKey.isBlank();
    }

    /* 국립중앙도서관에 이 ISBN 종이책이 있나. 실패하면 EXTERNAL_API_ERROR */
    public boolean hasOfflineCopy(String isbn13) {
        if (!hasKey()) {
            throw new IllegalStateException("국립중앙 키(external.nlk.api-key ← .env의 NLK_API_KEY)가 비어 있어요.");
        }
        apiUsageService.tryUse(ApiName.NLK);       // 한도 없음 = 세기만 (늘 true)
        String body;
        try {
            byte[] bytes = restClient.get()
                    .uri(b -> b.path("/NL/search/openApi/search.do")
                            .queryParam("key", apiKey)
                            .queryParam("detailSearch", "true")
                            .queryParam("isbnOp", "isbn")
                            .queryParam("isbnCode", isbn13)
                            .queryParam("apiType", "json")
                            .queryParam("systemType", "오프라인자료")
                            .build())
                    .retrieve()
                    .body(byte[].class);
            body = bytes == null ? "" : new String(bytes, StandardCharsets.UTF_8);
        } catch (RestClientException e) {
            log.warn("국립중앙 요청 실패 ({}): {}", isbn13, D4lClient.causeOf(e));   // 원인 이름만 (키가 든 주소는 안 찍음)
            throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR);
        }
        return parse(body);
    }

    /* 응답 읽기 (테스트에서 글자만 넣어 보려고 따로) */
    boolean parse(String body) {
        SearchResponse res;
        try {
            res = jsonMapper.readValue(body, SearchResponse.class);
        } catch (JacksonException e) {
            log.warn("국립중앙 응답을 JSON으로 못 읽음");
            throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR);
        }
        if (res.errorCode() != null) {
            log.warn("국립중앙 오류 응답: {} {}", res.errorCode(), res.errorMsg());
            throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR);
        }
        return res.total() != null && res.total() > 0;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record SearchResponse(
            @JsonProperty("total") Integer total,
            @JsonProperty("errorCode") String errorCode,
            @JsonProperty("errorMsg") String errorMsg) {
    }
}
