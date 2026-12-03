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
import org.springframework.web.client.RestClientResponseException;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.usage.domain.ApiName;
import com.mercury.backend.usage.service.ApiUsageService;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/*
 * 카카오 책 검색 (GET https://dapi.kakao.com/v3/search/book, 헤더 Authorization: KakaoAK 키)
 * ISBN 한 권 찾기 (인기 도서 수집의 P4, 책 상세 BOOK-03)
 * [6.5] 제목 검색 (다른 판 찾기, 규칙 B9)
 * 키 = 카카오 로그인과 같은 REST API 키 (external.kakao.rest-api-key ← .env의 KAKAO_REST_API_KEY)
 * 오류는 HTTP 상태 코드로 와요(401 등, 규칙 0-3) → RestClientException
 * [BOOK-06] 제목·저자 검색 (S14 [제목·저자로] 탭, API-BOOK-02). 한 쪽씩, 정확도순
 * [7.4] 부를 때마다 KAKAO_BOOK 몫 1 (NFR-10 ⑤, 하루 30,000). 카카오가 한도 초과(-10)를 주면 그날은 멈춤 (NFR-10 ⑦)
 *       멈춘 날 부르면 카카오에 요청하지 않고 EXTERNAL_API_ERROR → 부르는 곳들이 이미 "카카오 실패"로 처리해요
 */
@Slf4j
@Component
public class KakaoBookClient {

    private final RestClient restClient;
    private final JsonMapper jsonMapper;
    private final String restApiKey;
    private final ApiUsageService apiUsageService;   // [7.4] 하루 몫 세기

    public KakaoBookClient(JsonMapper jsonMapper, ApiUsageService apiUsageService,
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

    public boolean hasKey() {
        return restApiKey != null && !restApiKey.isBlank();
    }

    /* ISBN 13자리로 한 권. 없으면 빈 값, 카카오가 실패하면 EXTERNAL_API_ERROR */
    public Optional<KakaoBookDoc> findByIsbn(String isbn13) {
        if (!hasKey()) {
            throw new IllegalStateException("카카오 키(external.kakao.rest-api-key ← .env의 KAKAO_REST_API_KEY)가 비어 있어요.");
        }
        return search(isbn13, "isbn", 10).stream().filter(d -> d.hasIsbn13(isbn13)).findFirst();
    }

    /*
     * [6.5] 제목으로 찾기 (다른 판 찾기, 규칙 B9). 카카오가 정한 순서(정확도순) 그대로 최대 size권
     * size는 카카오 규칙상 1~50
     */
    public List<KakaoBookDoc> searchByTitle(String title, int size) {
        if (!hasKey()) {
            throw new IllegalStateException("카카오 키(external.kakao.rest-api-key ← .env의 KAKAO_REST_API_KEY)가 비어 있어요.");
        }
        return search(title, "title", size);
    }

    /*
     * [BOOK-06] 제목·저자 검색 (S14). target을 안 보내요 → 카카오가 제목·저자·출판사 어디에 있든 찾아서 정확도순으로 줘요
     * page 1~50, size 1~50 (카카오 규칙. 범위 검사는 부르는 쪽 BookSearchService가 먼저 해요)
     * 몫 세기·-10 멈춤은 아래 call()이 그대로 해요 (7.4) → 검색 한 번 = KAKAO_BOOK 1
     */
    public KakaoBookPage searchBooks(String query, int page, int size) {
        if (!hasKey()) {
            throw new IllegalStateException("카카오 키(external.kakao.rest-api-key ← .env의 KAKAO_REST_API_KEY)가 비어 있어요.");
        }
        return parsePage(call(query, null, page, size));
    }

    /* 카카오 책 검색 한 번 → 책 목록만 (ISBN 찾기·제목 찾기가 같이 씀). 쪽 번호는 안 보냄 = 카카오 기본 1쪽 */
    private List<KakaoBookDoc> search(String query, String target, int size) {
        return parse(call(query, target, null, size));
    }

    /*
     * 카카오 책 검색을 실제로 한 번 부르고 받은 글자(JSON)를 그대로 돌려줘요
     * [BOOK-06] target·page가 null이면 그 칸을 주소에 안 붙여요 (null을 붙이면 "target=" 빈 값이 가요)
     */
    private String call(String query, String target, Integer page, int size) {
        // [7.4] ① 부르기 전에 몫 1. 오늘 멈췄거나(-10) 30,000을 다 썼으면 카카오에 안 보내고 실패
        if (!apiUsageService.tryUse(ApiName.KAKAO_BOOK)) {
            log.info("카카오 책 검색: 오늘 몫을 다 써서 부르지 않음");
            throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR);
        }
        String body;
        try {
            byte[] bytes = restClient.get()
                    .uri(b -> {
                        b.path("/v3/search/book").queryParam("query", query);
                        if (target != null) {
                            b.queryParam("target", target);
                        }
                        if (page != null) {
                            b.queryParam("page", page);
                        }
                        return b.queryParam("size", size).build();
                    })
                    .header("Authorization", "KakaoAK " + restApiKey)
                    .retrieve()
                    .body(byte[].class);
            body = bytes == null ? "" : new String(bytes, StandardCharsets.UTF_8);
        } catch (RestClientResponseException e) {
            // [7.4] ② 카카오가 오류 응답(4xx·5xx)을 줌. 한도 초과면 그날 멈춤을 남김 → 다음 요청부터 ①에서 막힘
            if (isQuotaExceeded(e.getStatusCode().value(), e.getResponseBodyAsString())) {
                apiUsageService.stopToday(ApiName.KAKAO_BOOK);
                log.warn("카카오 책 검색 한도 초과(-10) → 오늘은 더 부르지 않음");
            } else {
                log.warn("카카오 책 검색 실패 ({}): HTTP {}", query, e.getStatusCode().value());
            }
            throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR);
        } catch (RestClientException e) {
            log.warn("카카오 책 검색 실패 ({}): {}", query, e.getClass().getSimpleName());   // 연결 안 됨·시간 초과 등
            throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR);
        }
        return body;
    }

    /*
     * [7.4] 카카오 "허용 요청 횟수 초과"인가 (api_research v4 6-C: 코드 -10, HTTP 400)
     * [추정] 책 검색의 -10 응답은 아직 실제로 받아 본 적이 없어요. 그래서 세 가지 중 하나면 한도 초과로 봐요
     *   - 본문 {"code": -10, …}  (카카오 공통 오류 표 모양)
     *   - HTTP 429 (Too Many Requests)
     *   - 본문에 "limit has been exceeded" (카카오 데브톡에 올라온 -10 문장)
     * 그 밖의 오류(401 키 오류 등)는 false → 그날 멈추지 않고 이번 요청만 실패
     */
    boolean isQuotaExceeded(int status, String body) {
        if (status == 429) {
            return true;
        }
        if (body == null || body.isBlank()) {
            return false;
        }
        try {
            JsonNode code = jsonMapper.readTree(body).get("code");   // 칸이 없으면 null
            if (code != null && code.isNumber() && code.intValue() == -10) {
                return true;
            }
        } catch (JacksonException e) {
            // JSON이 아니면 아래 글자 검사로
        }
        return body.toLowerCase().contains("limit has been exceeded");
    }

    /* 응답 → 책 목록 (테스트에서 글자만 넣어 보려고 따로) */
    List<KakaoBookDoc> parse(String body) {
        return parsePage(body).docs();   // [BOOK-06] 읽는 일은 parsePage 하나로 모음
    }

    /* [BOOK-06] 응답 → 책 목록 + meta(몇 권·마지막 쪽인지). 못 읽으면 EXTERNAL_API_ERROR */
    KakaoBookPage parsePage(String body) {
        try {
            return jsonMapper.readValue(body, KakaoBookPage.class);
        } catch (JacksonException e) {
            log.warn("카카오 책 검색 응답을 못 읽음");
            throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR);
        }
    }
}