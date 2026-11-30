package com.mercury.backend.external.kakao;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.usage.domain.ApiName;
import com.mercury.backend.usage.service.ApiUsageService;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/*
 * [8.2] 카카오 로컬 주소 → 좌표 (API-ADM-18, ADM-03 ②)
 * GET https://dapi.kakao.com/v2/local/search/address.json?query=주소&size=5 , 헤더 Authorization: KakaoAK 키
 * 키 = 책 검색·카카오 로그인과 같은 REST API 키 (.env의 KAKAO_REST_API_KEY). 새 설정 없음
 * 부르기 직전에 KAKAO_LOCAL로 세요 (한도 없음 = 세기만, NlkClient와 같은 방식)
 * 키는 헤더로 가서 주소(URL)에 안 찍혀요
 */
@Slf4j
@Component
public class KakaoLocalClient {

    static final int SIZE = 5;   // 후보 최대 5개 (관리자가 고름)

    private final RestClient restClient;
    private final JsonMapper jsonMapper;
    private final String restApiKey;
    private final ApiUsageService apiUsageService;

    @Autowired
    public KakaoLocalClient(JsonMapper jsonMapper, ApiUsageService apiUsageService,
            @Value("${external.kakao.rest-api-key:}") String restApiKey,
            @Value("${external.kakao.dapi-base-url:https://dapi.kakao.com}") String baseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.restClient = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
        this.jsonMapper = jsonMapper;
        this.restApiKey = restApiKey;
        this.apiUsageService = apiUsageService;
    }

    /* 주소로 좌표 후보 찾기. 0건이면 빈 목록, 키가 없거나 카카오가 실패하면 502 EXTERNAL_API_ERROR */
    public List<KakaoAddressDoc> searchAddress(String address) {
        if (restApiKey == null || restApiKey.isBlank()) {
            log.warn("카카오 키(external.kakao.rest-api-key ← .env의 KAKAO_REST_API_KEY)가 비어 있어요.");
            throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR);
        }
        apiUsageService.tryUse(ApiName.KAKAO_LOCAL);   // 한도 없음 = 세기만 (늘 true)
        String body;
        try {
            byte[] bytes = restClient.get()
                    .uri(b -> b.path("/v2/local/search/address.json")
                            .queryParam("query", address)
                            .queryParam("size", SIZE)
                            .build())
                    .header("Authorization", "KakaoAK " + restApiKey)
                    .retrieve()
                    .body(byte[].class);
            body = bytes == null ? "" : new String(bytes, StandardCharsets.UTF_8);
        } catch (RestClientException e) {
            log.warn("카카오 주소 검색 실패: {}", e.getClass().getSimpleName());   // 주소·키는 안 찍음
            throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR);
        }
        return parse(body);
    }

    /* 응답 글자 → 후보 목록 (테스트에서 글자만 넣어 보려고 따로) */
    List<KakaoAddressDoc> parse(String body) {
        try {
            SearchResponse res = jsonMapper.readValue(body, SearchResponse.class);
            return res.documents() == null ? List.of() : res.documents();
        } catch (JacksonException e) {
            log.warn("카카오 주소 검색 응답을 못 읽음");
            throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record SearchResponse(@JsonProperty("documents") List<KakaoAddressDoc> documents) {
    }
}
