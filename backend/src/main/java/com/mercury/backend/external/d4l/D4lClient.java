package com.mercury.backend.external.d4l;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriBuilder;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.usage.domain.ApiName;
import com.mercury.backend.usage.service.ApiLimitReachedException;
import com.mercury.backend.usage.service.ApiUsageService;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/*
 * 도서관 정보나루 (http://data4library.kr/api/…?authKey=키&format=json)
 * 인기대출(loanItemSrch)·급상승(hotTrend) = 새벽 수집 (60초). [7.4] NARU_BATCH 몫으로 세요
 * [6.5] 책 상세(srchDtlList)·소장 도서관(libSrchByBook) = 사람이 기다리는 요청 → 짧은 제한 + 하루 몫 세기
 * - 오류도 HTTP 200으로 와요. 본문의 response.errCode / response.error가 있으면 실패 (규칙 0-3)
 * - 키가 주소에 들어가서, 실패 로그에 예외 전체(주소 포함)를 찍지 않아요 (NFR-01)
 * - 60초 제한(10/29 결정). 재시도 2번은 sync 쪽에서
 */
@Slf4j
@Component
public class D4lClient {

    static final String DEFAULT_BASE_URL = "http://data4library.kr/api";
    private static final String SEOUL_REGION = "11";
    private static final int LOAN_PAGE_SIZE = 200;      // 규칙 P7: 200권 받아 상위 100권 저장

    private static final String MAPPING_ERROR = "isbnMpngErr";   // "ISBN에 해당하는 도서가 없습니다" (규칙 B6)

    private final RestClient restClient;        // 새벽 수집용 (60초)
    private final RestClient quickClient;       // [6.5] 사람이 기다리는 요청용 (10초. 소장은 서비스가 8초에 먼저 끊음)
    private final JsonMapper jsonMapper;
    private final String apiKey;
    private final ApiUsageService apiUsageService;   // [6.5] 하루 몫 세기

    @Autowired
    public D4lClient(JsonMapper jsonMapper, ApiUsageService apiUsageService,
            @Value("${external.d4l.api-key:}") String apiKey,
            @Value("${external.d4l.base-url:" + DEFAULT_BASE_URL + "}") String baseUrl) {
        this.restClient = RestClient.builder().baseUrl(baseUrl).requestFactory(factory(10, 60)).build();
        this.quickClient = RestClient.builder().baseUrl(baseUrl).requestFactory(factory(3, 10)).build();
        this.jsonMapper = jsonMapper;
        this.apiKey = apiKey;
        this.apiUsageService = apiUsageService;
    }

    private static SimpleClientHttpRequestFactory factory(int connectSeconds, int readSeconds) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(connectSeconds));
        factory.setReadTimeout(Duration.ofSeconds(readSeconds));
        return factory;
    }

    /*
     * 인기대출: 서울, startDt~endDt, 연령·성별 조건은 ageParams(예: {"age": "20", "gender": "1"}, 전체면 빈 맵)
     * 돌려주는 값: 응답 순서 그대로 최대 200권
     */
    public List<D4lLoanDoc> loanItems(LocalDate startDt, LocalDate endDt, Map<String, String> ageGenderParams) {
        useBatch();                                       // [7.4] NARU_BATCH 몫 1
        String body = get(b -> {
            b.path("/loanItemSrch")
                    .queryParam("region", SEOUL_REGION)
                    .queryParam("startDt", startDt.toString())
                    .queryParam("endDt", endDt.toString())
                    .queryParam("pageNo", 1)
                    .queryParam("pageSize", LOAN_PAGE_SIZE);
            ageGenderParams.forEach(b::queryParam);
            return b;
        }, "loanItemSrch", restClient);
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
        useBatch();                                       // [7.4] NARU_BATCH 몫 1
        String body = get(b -> b.path("/hotTrend").queryParam("searchDt", searchDt.toString()), "hotTrend", restClient);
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

    /*
     * [6.5] 책 상세 (srchDtlList). NARU_DETAIL 몫을 1 씀
     * - 정보나루에 없는 책(isbnMpngErr)이면 빈 값 (규칙 B6: 부른 쪽이 d4l_fetched_at을 채워 다시 안 부름)
     * - 몫을 다 썼으면 ApiLimitReachedException, 그 밖의 실패는 EXTERNAL_API_ERROR
     */
    public Optional<D4lBookDetail> bookDetail(String isbn13) {
        if (!apiUsageService.tryUse(ApiName.NARU_DETAIL)) {
            throw new ApiLimitReachedException(ApiName.NARU_DETAIL);
        }
        String body = get(b -> b.path("/srchDtlList").queryParam("isbn13", isbn13), "srchDtlList", quickClient);
        return parseBookDetail(body);
    }

    /* srchDtlList 응답 읽기 (테스트에서 글자만 넣어 보려고 따로) */
    Optional<D4lBookDetail> parseBookDetail(String body) {
        D4lResponses.DetailBody res = read(body, D4lResponses.DetailResponse.class, "srchDtlList").response();
        if (res != null && MAPPING_ERROR.equals(res.errCode())) {
            return Optional.empty();
        }
        checkError(res == null ? null : res.errCode(), res == null ? null : res.error(), res == null, "srchDtlList", body);
        if (res.detail() == null) {
            return Optional.empty();
        }
        return res.detail().stream().map(D4lResponses.DetailWrap::book).filter(d -> d != null).findFirst();
    }

    /*
     * [6.5] 이 ISBN을 가진 서울 도서관 코드들 (libSrchByBook, region=11, pageSize=1000, 규칙 C1)
     * NARU_HOLDING 몫을 1 씀. 몫을 다 썼으면 ApiLimitReachedException, 그 밖의 실패는 EXTERNAL_API_ERROR
     */
    public List<String> holdingLibCodes(String isbn13) {
        if (!apiUsageService.tryUse(ApiName.NARU_HOLDING)) {
            throw new ApiLimitReachedException(ApiName.NARU_HOLDING);
        }
        String body = get(b -> b.path("/libSrchByBook")
                .queryParam("isbn", isbn13)
                .queryParam("region", SEOUL_REGION)
                .queryParam("pageSize", 1000), "libSrchByBook", quickClient);
        return parseHoldingLibCodes(body);
    }

    /* libSrchByBook 응답 → libCode 목록 (0곳이면 빈 목록) */
    List<String> parseHoldingLibCodes(String body) {
        D4lResponses.HoldingBody res = read(body, D4lResponses.HoldingResponse.class, "libSrchByBook").response();
        checkError(res == null ? null : res.errCode(), res == null ? null : res.error(), res == null, "libSrchByBook", body);
        if (res.libs() == null) {
            return List.of();
        }
        return res.libs().stream()
                .map(D4lResponses.LibWrap::lib)
                .filter(l -> l != null && l.libCode() != null && !l.libCode().isBlank())
                .map(l -> l.libCode().strip())
                .distinct()
                .toList();
    }

    /*
     * [7.4] 새벽 수집(인기대출·급상승) 1번 = NARU_BATCH 몫 1 (ERD 4-21, 운영 500)
     * 다시 부르기(Retrier)도 실제 호출이라 1번씩 세고, 몫을 다 쓰면 ApiLimitReachedException
     * → Retrier는 BusinessException만 다시 부르니 바로 밖으로 → 수집기가 FAILED로 남기고 다음 날 다시 (규칙 ④)
     */
    private void useBatch() {
        if (!apiUsageService.tryUse(ApiName.NARU_BATCH)) {
            throw new ApiLimitReachedException(ApiName.NARU_BATCH);
        }
    }

    private String get(java.util.function.Function<UriBuilder, UriBuilder> path, String apiName, RestClient client) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("정보나루 키(external.d4l.api-key ← .env의 D4L_API_KEY)가 비어 있어요.");
        }
        try {
            byte[] bytes = client.get()
                    .uri(b -> path.apply(b).queryParam("authKey", apiKey).queryParam("format", "json").build())
                    .retrieve()
                    .body(byte[].class);
            return bytes == null ? "" : new String(bytes, StandardCharsets.UTF_8);
        } catch (RestClientException e) {
            log.warn("정보나루 {} 요청 실패: {}", apiName, causeOf(e));   // e 전체에는 키가 든 주소가 있어서 원인 이름만
            throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR);
        }
    }

    /*
     * 실패 원인 이름 (키가 든 주소는 안 찍음). 예: "SocketTimeoutException: Connect timed out"(연결 못 함),
     * "SocketTimeoutException: Read timed out"(연결은 됐는데 응답이 늦음), "UnknownHostException"(주소를 못 찾음),
     * "ConnectException"(거절). 시간 초과 문장만 같이 찍어요(다른 예외 문장엔 주소가 들어갈 수 있어서)
     */
    public static String causeOf(RestClientException e) {
        Throwable cause = e.getMostSpecificCause();
        String name = e.getClass().getSimpleName() + " caused by " + cause.getClass().getSimpleName();
        return cause instanceof java.net.SocketTimeoutException ? name + ": " + cause.getMessage() : name;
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