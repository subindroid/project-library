package com.mercury.backend.external.d4l;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriBuilder;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/*
 * 도서관 정보나루 (<http://data4library.kr/api/…?authKey=키&format=json>)
 * 지금은 인기대출(loanItemSrch)·급상승(hotTrend)만. 소장 조회·책 상세는 6.5에서 여기에 더해요
 * - 오류도 HTTP 200으로 와요. 본문의 response.errCode / response.error가 있으면 실패 (규칙 0-3)
 * - 키가 주소에 들어가서, 실패 로그에 예외 전체(주소 포함)를 찍지 않아요 (NFR-01)
 * - 60초 제한(10/29 결정). 재시도 2번은 sync 쪽에서
 */
@Slf4j
@Component
public class D4lClient {

    static final String DEFAULT_BASE_URL = "<http://data4library.kr/api>";
    private static final String SEOUL_REGION = "11";
    private static final int LOAN_PAGE_SIZE = 200;      // 규칙 P7: 200권 받아 상위 100권 저장

    private final RestClient restClient;
    private final JsonMapper jsonMapper;
    private final String apiKey;

    @Autowired
    public D4lClient(JsonMapper jsonMapper,
            @Value("${external.d4l.api-key:}") String apiKey,
            @Value("${external.d4l.base-url:" + DEFAULT_BASE_URL + "}") String baseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(10));
        factory.setReadTimeout(Duration.ofSeconds(60));
        this.restClient = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
        this.jsonMapper = jsonMapper;
        this.apiKey = apiKey;
    }

    /*
     * 인기대출: 서울, startDt~endDt, 연령·성별 조건은 ageParams(예: {"age": "20", "gender": "1"}, 전체면 빈 맵)
     * 돌려주는 값: 응답 순서 그대로 최대 200권
     */
    public List<D4lLoanDoc> loanItems(LocalDate startDt, LocalDate endDt, Map<String, String> ageGenderParams) {
        String body = get(b -> {
            b.path("/loanItemSrch")
                    .queryParam("region", SEOUL_REGION)
                    .queryParam("startDt", startDt.toString())
                    .queryParam("endDt", endDt.toString())
                    .queryParam("pageNo", 1)
                    .queryParam("pageSize", LOAN_PAGE_SIZE);
            ageGenderParams.forEach(b::queryParam);
            return b;
        }, "loanItemSrch");
        D4lResponses.LoanBody res = read(body, D4lResponses.LoanResponse.class, "loanItemSrch").response();
        checkError(res == null ? null : res.errCode(), res == null ? null : res.error(), res == null, "loanItemSrch", body);
        List<D4lLoanDoc> docs = new ArrayList<>();
        if (res.docs() != null) {
            res.docs().stream().map(D4lResponses.LoanWrap::doc).filter(d -> d != null).forEach(docs::add);
        }
        return docs;
    }

    /* 급상승: searchDt를 넣으면 그날 포함 최근 3일치(하루 최대 5권). 전국 기준(지역 조건 없음) */
    public List<D4lTrendDay> hotTrend(LocalDate searchDt) {
        String body = get(b -> b.path("/hotTrend").queryParam("searchDt", searchDt.toString()), "hotTrend");
        D4lResponses.TrendBody res = read(body, D4lResponses.TrendResponse.class, "hotTrend").response();
        checkError(res == null ? null : res.errCode(), res == null ? null : res.error(), res == null, "hotTrend", body);
        List<D4lTrendDay> days = new ArrayList<>();
        if (res.results() != null) {
            for (D4lResponses.TrendResultWrap wrap : res.results()) {
                D4lResponses.TrendResult r = wrap.result();
                if (r == null || r.date() == null) {
                    continue;
                }
                List<D4lTrendDoc> docs = r.docs() == null ? List.of()
                        : r.docs().stream().map(D4lResponses.TrendWrap::doc).filter(d -> d != null).toList();
                days.add(new D4lTrendDay(LocalDate.parse(r.date()), docs));
            }
        }
        return days;
    }

    private String get(java.util.function.Function<UriBuilder, UriBuilder> path, String apiName) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("정보나루 키(external.d4l.api-key ← .env의 D4L_API_KEY)가 비어 있어요.");
        }
        try {
            byte[] bytes = restClient.get()
                    .uri(b -> path.apply(b).queryParam("authKey", apiKey).queryParam("format", "json").build())
                    .retrieve()
                    .body(byte[].class);
            return bytes == null ? "" : new String(bytes, StandardCharsets.UTF_8);
        } catch (RestClientException e) {
            log.warn("정보나루 {} 요청 실패: {}", apiName, e.getClass().getSimpleName());   // e 전체에는 키가 든 주소가 있음
            throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR);
        }
    }

    private <T> T read(String body, Class<T> type, String apiName) {
        try {
            return jsonMapper.readValue(body, type);
        } catch (JacksonException e) {
            log.warn("정보나루 {} 응답을 JSON으로 못 읽음: {}", apiName, abbreviate(body));
            throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR);
        }
    }

    private static void checkError(String errCode, String error, boolean empty, String apiName, String body) {
        if (empty || errCode != null || error != null) {
            log.warn("정보나루 {} 오류 응답: {}", apiName, abbreviate(body));
            throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR);
        }
    }

    private static String abbreviate(String body) {
        if (body == null) {
            return "null";
        }
        return body.length() > 300 ? body.substring(0, 300) + "…" : body;
    }
}