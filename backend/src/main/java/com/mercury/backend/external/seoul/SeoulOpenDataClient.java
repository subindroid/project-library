package com.mercury.backend.external.seoul;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/*
 * 서울 열린데이터 도서관 목록 받기 (WBS 5.2 일부, DATA-01·02)
 * 주소: http://openapi.seoul.go.kr:8088/{키}/json/{서비스}/{시작}/{끝}/  (한 번에 1,000줄까지)
 * - 실패해도 HTTP 200이고, 키 오류 등은 json을 달라고 해도 XML로 와요 → JSON으로 못 읽으면 실패로 봄 (API 조사 v4 1장)
 * - 받은 줄 수가 list_total_count와 다르면 실패 (데이터 점검 규칙 1-3 안전장치)
 * - 60초 제한(10/29 결정). 재시도 2번은 수집(sync) 쪽에서 해요.
 * - 키는 주소 안에 들어가요. 그래서 오류 로그에 예외 전체(주소 포함)를 찍지 않아요 (NFR-01)
 * - 응답은 글자(String)가 아니라 바이트로 받아 UTF-8로 읽어요. 서버가 글자 인코딩을 안 알려 줘도 한글이 안 깨지게
 */
@Slf4j
@Component
public class SeoulOpenDataClient {
    static final String DEFAULT_BASE_URL = "http://openapi.seoul.go.kr:8088";
    private static final int PAGE_SIZE = 1000;
    private static final String OK_CODE = "INFO-000";

    private final RestClient restClient;
    private final JsonMapper jsonMapper;
    private final String apiKey;

    public SeoulOpenDataClient(JsonMapper jsonMapper, @Value("${external.seoul.api-key:}") String apiKey) {
        this(jsonMapper, apiKey, DEFAULT_BASE_URL);
    }

    /*
     * 주소를 바꿔 끼우는 생성자 (테스트·가짜 서버용). Spring은 @Autowired가 붙은 이 생성자를 써요
     * external.seoul.base-url을 안 적으면 진짜 서울 주소
     */
    @Autowired
    public SeoulOpenDataClient(JsonMapper jsonMapper,
            @Value("${external.seoul.api-key:}") String apiKey,
            @Value("${external.seoul.base-url:" + DEFAULT_BASE_URL + "}") String baseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(10));
        factory.setReadTimeout(Duration.ofSeconds(60));
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .build();
        this.jsonMapper = jsonMapper;
        this.apiKey = apiKey;
    }

    /* 그 서비스의 도서관을 전부 받음 (1,000줄씩 나눠서 한 리스트에 모음) */
    public List<SeoulLibraryRow> fetchAll(SeoulLibraryService service) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("서울 API 키(external.seoul.api-key ← .env의 SEOUL_API_KEY)가 비어 있어요.");
        }
        List<SeoulLibraryRow> all = new ArrayList<>();
        int start = 1;
        int total;
        do {
            SeoulLibraryPage page = fetchPage(service, start, start + PAGE_SIZE - 1);
            total = page.totalCount();
            if (page.rows() != null) {
                all.addAll(page.rows());
            }
            start += PAGE_SIZE;
        } while (start <= total);

        if (all.size() != total) {
            log.warn("서울 {} 받은 줄 수가 달라요: list_total_count={}, 받은 줄={}", service, total, all.size());
            throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR);
        }
        log.info("서울 {} {}줄 받음", service, all.size());
        return all;
    }

    private SeoulLibraryPage fetchPage(SeoulLibraryService service, int start, int end) {
        byte[] bytes;
        try {
            bytes = restClient.get() // GET 요청
                    .uri("/{key}/json/{service}/{start}/{end}/", apiKey, service.serviceName(), start, end) // 요청 주소
                    .retrieve()
                    .body(byte[].class); // 응답 본문을 바이트 배열로 받음
        } catch (RestClientException e) {
            // e를 통째로 찍으면 메시지에 키가 든 주소가 나와요 → 종류만 찍음
            log.warn("서울 {} 요청 실패 ({}~{}): {}", service, start, end, e.getClass().getSimpleName());
            throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR);
        }
        String body = (bytes == null) ? "" : new String(bytes, StandardCharsets.UTF_8);
        return parsePage(body, service);
    }

    /* 응답 글자 → SeoulLibraryPage. 네트워크 없이 테스트하려고 따로 뺌. 응답을 자바 객체로 바꾸고 성공인지 확인*/
    SeoulLibraryPage parsePage(String body, SeoulLibraryService service) {
        Map<String, SeoulLibraryPage> wrapper;
        try {
            wrapper = jsonMapper.readValue(body, new TypeReference<Map<String, SeoulLibraryPage>>() {});
        } catch (JacksonException e) {
            log.warn("서울 {} 응답을 JSON으로 못 읽음(키 오류면 XML로 옴): {}", service, abbreviate(body));
            throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR);
        }
        SeoulLibraryPage page = wrapper.get(service.serviceName());
        if (page == null || page.result() == null || !OK_CODE.equals(page.result().code())) {
            log.warn("서울 {} 오류 응답: {}", service, abbreviate(body));
            throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR);
        }
        return page;
    }

    // ===== [6.1] 문화행사 (culturalEventInfo, 약 19,580줄 → 1,000줄씩 약 20번) =====

    static final String EVENT_SERVICE = "culturalEventInfo";
    public static final int EVENT_PAGE_SIZE = PAGE_SIZE;

    /*
     * 문화행사 한 쪽(start~end번째 줄). 전부 받기는 수집(EventCollector)이 쪽마다 재시도하면서 해요
     * (20번 중 한 번이 실패했을 때 처음부터 다시 받지 않으려고)
     */
    public SeoulEventPage fetchEventPage(int start, int end) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("서울 API 키(external.seoul.api-key ← .env의 SEOUL_API_KEY)가 비어 있어요.");
        }
        byte[] bytes;
        try {
            bytes = restClient.get()
                    .uri("/{key}/json/{service}/{start}/{end}/", apiKey, EVENT_SERVICE, start, end)
                    .retrieve()
                    .body(byte[].class);
        } catch (RestClientException e) {
            log.warn("서울 문화행사 요청 실패 ({}~{}): {}", start, end, e.getClass().getSimpleName());
            throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR);
        }
        return parseEventPage(bytes == null ? "" : new String(bytes, StandardCharsets.UTF_8));
    }

    /* 응답 글자 → SeoulEventPage. 네트워크 없이 테스트하려고 따로 뺐어요 */
    SeoulEventPage parseEventPage(String body) {
        Map<String, SeoulEventPage> wrapper;
        try {
            wrapper = jsonMapper.readValue(body, new TypeReference<Map<String, SeoulEventPage>>() {});
        } catch (JacksonException e) {
            log.warn("서울 문화행사 응답을 JSON으로 못 읽음(키 오류면 XML로 옴): {}", abbreviate(body));
            throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR);
        }
        SeoulEventPage page = wrapper.get(EVENT_SERVICE);
        if (page == null || page.result() == null || !OK_CODE.equals(page.result().code())) {
            log.warn("서울 문화행사 오류 응답: {}", abbreviate(body));
            throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR);
        }
        return page;
    }

    /* 로그에 찍을 응답 본문 짧게 */
    private static String abbreviate(String body) {
        if (body == null) {
            return "null";
        }
        return body.length() > 300 ? body.substring(0, 300) + "…" : body;
    }
}