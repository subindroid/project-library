package com.mercury.backend.external.kakao;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/*
 * 카카오 책 검색 (GET <https://dapi.kakao.com/v3/search/book>, 헤더 Authorization: KakaoAK 키)
 * 지금은 ISBN 한 권 찾기만 (인기 도서 수집의 P4). 제목 검색·다른 판은 6.5에서 더해요
 * 키 = 카카오 로그인과 같은 REST API 키 (external.kakao.rest-api-key ← .env의 KAKAO_REST_API_KEY)
 * 오류는 HTTP 상태 코드로 와요(401 등, 규칙 0-3) → RestClientException
 */
@Slf4j
@Component
public class KakaoBookClient {

    private final RestClient restClient;
    private final JsonMapper jsonMapper;
    private final String restApiKey;

    public KakaoBookClient(JsonMapper jsonMapper,
            @Value("${external.kakao.rest-api-key:}") String restApiKey,
            @Value("${external.kakao.dapi-base-url:<https://dapi.kakao.com>}") String baseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.restClient = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
        this.jsonMapper = jsonMapper;
        this.restApiKey = restApiKey;
    }

    public boolean hasKey() {
        return restApiKey != null && !restApiKey.isBlank();
    }

    /* ISBN 13자리로 한 권. 없으면 빈 값, 카카오가 실패하면 EXTERNAL_API_ERROR */
    public Optional<KakaoBookDoc> findByIsbn(String isbn13) {
        if (!hasKey()) {
            throw new IllegalStateException("카카오 키(external.kakao.rest-api-key ← .env의 KAKAO_REST_API_KEY)가 비어 있어요.");
        }
        String body;
        try {
            byte[] bytes = restClient.get()
                    .uri(b -> b.path("/v3/search/book").queryParam("query", isbn13).queryParam("target", "isbn").build())
                    .header("Authorization", "KakaoAK " + restApiKey)
                    .retrieve()
                    .body(byte[].class);
            body = bytes == null ? "" : new String(bytes, StandardCharsets.UTF_8);
        } catch (RestClientException e) {
            log.warn("카카오 책 검색 실패 ({}): {}", isbn13, e.getClass().getSimpleName());
            throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR);
        }
        try {
            SearchResponse res = jsonMapper.readValue(body, SearchResponse.class);
            if (res.documents() == null) {
                return Optional.empty();
            }
            return res.documents().stream().filter(d -> d.hasIsbn13(isbn13)).findFirst();
        } catch (JacksonException e) {
            log.warn("카카오 책 검색 응답을 못 읽음 ({})", isbn13);
            throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record SearchResponse(@JsonProperty("documents") List<KakaoBookDoc> documents) {
    }
}