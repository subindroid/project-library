package com.mercury.backend.ai.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.io.OutputStream;
import java.lang.reflect.Constructor;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.mercury.backend.ai.dto.AiSearchRequest;
import com.mercury.backend.ai.dto.AiSearchResponse;
import com.mercury.backend.ai.dto.AiSearchResponse.AiConditions;
import com.mercury.backend.external.openai.OpenAiClient;
import com.mercury.backend.global.config.TimeConfig;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.library.domain.District;
import com.mercury.backend.library.repository.DistrictRepository;
import com.mercury.backend.library.service.DistrictService;
import com.mercury.backend.usage.repository.ApiUsageDailyRepository;
import com.mercury.backend.usage.service.ApiUsageService;
import com.sun.net.httpserver.HttpServer;

import tools.jackson.databind.json.JsonMapper;

/*
 * [7.2] AI-01 전체 흐름 (가짜 OpenAI = 내 PC 안의 작은 서버, 7.1 AiRecommendServiceTest와 같은 방법)
 * 가짜는 인터페이스(저장소)에만 mock, 서비스는 진짜로 만들어요 (수빈 PC Mockito 규칙)
 * 시계: 2026-11-28(토) 14:05 서울
 */
class AiSearchServiceTest {

    private static final String GOOD_ANSWER = """
            {"days":["MON","TUE","WED","THU","FRI"],"from":"19:00","to":"21:00","quick":[],"district":"마포구","keyword":""}
            """;

    private final JsonMapper mapper = JsonMapper.builder().build();
    private HttpServer server;
    private String base;
    private final AtomicInteger aiCalls = new AtomicInteger();
    private final AtomicReference<String> aiAnswer = new AtomicReference<>(GOOD_ANSWER);
    private final AtomicReference<String> receivedBody = new AtomicReference<>();
    private volatile int aiStatus = 200;
    private volatile int sleepMillis = 0;
    private DistrictService districtService;
    private ApiUsageService apiUsageService;
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-28T05:05:00Z"), TimeConfig.SEOUL);

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            aiCalls.incrementAndGet();
            receivedBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            try {
                Thread.sleep(sleepMillis);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            String body = aiStatus != 200 ? "{\"error\":{\"message\":\"server\"}}"
                    : mapper.writeValueAsString(Map.of(
                            "choices", List.of(Map.of("finish_reason", "stop",
                                    "message", Map.of("content", aiAnswer.get()))),
                            "usage", Map.of("prompt_tokens", 300, "completion_tokens", 40)));
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(aiStatus, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
        server.start();
        base = "http://127.0.0.1:" + server.getAddress().getPort();

        DistrictRepository districtRepository = mock(DistrictRepository.class);
        when(districtRepository.findAllByOrderBySortOrderAsc()).thenReturn(List.of(
                district("0008", "강남구", 1), district("0011", "마포구", 2), district("0017", "종로구", 3)));
        districtService = new DistrictService(districtRepository);
        apiUsageService = new ApiUsageService(mock(ApiUsageDailyRepository.class), clock, 400, 100, 500, 2500, 30000, 450);
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    /* key = OpenAI 키 ("" = 없음), timeoutSeconds = 말로 검색 기다리는 시간 */
    private AiSearchService service(String key, int timeoutSeconds) {
        OpenAiClient openAi = new OpenAiClient(mapper, key, "test-model", 50, "", base);
        return new AiSearchService(openAi, districtService, apiUsageService, mapper, clock, timeoutSeconds, "");
    }

    /* search가 503 AI_FAILED로 끝나는지 */
    private static void assertAiFailed(AiSearchService service, String sentence) {
        assertThatThrownBy(() -> service.search(new AiSearchRequest(sentence)))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.AI_FAILED));
    }

    @Test
    void AI가_답하면_조건과_요약_한_줄() {
        AiSearchResponse res = service("test-key", 30).search(new AiSearchRequest("퇴근하고 평일 저녁에 갈 수 있는 마포 도서관"));

        assertThat(res.conditions()).isEqualTo(new AiConditions(
                List.of("MON", "TUE", "WED", "THU", "FRI"), "19:00", "21:00", List.of(), "0011", null));
        assertThat(res.summary()).isEqualTo("평일 · 19:00~21:00 · 마포구");
        // AI에 보낸 글: 오늘 날짜·요일·시각, 구 이름 enum, 사용자 문장
        assertThat(receivedBody.get()).contains("2026-11-28 토요일", "14:05", "\"search_conditions\"",
                "퇴근하고 평일 저녁에 갈 수 있는 마포 도서관");
    }

    @Test
    void OpenAI_오류면_503_AI_FAILED() {
        aiStatus = 500;
        assertAiFailed(service("test-key", 30), "퇴근하고 평일 저녁에 갈 수 있는 마포 도서관");
        assertThat(aiCalls.get()).isEqualTo(1);              // 다시 부르지 않아요 (다시 시도는 사용자가 버튼으로)
    }

    @Test
    void 정한_시간을_넘기면_503() {
        sleepMillis = 2_000;
        assertAiFailed(service("test-key", 1), "정독도서관 주말에 열어?");
    }

    @Test
    void AI가_허용값_밖이나_빈_조건이면_503() {
        aiAnswer.set("{\"days\":[],\"from\":\"\",\"to\":\"\",\"quick\":[],\"district\":\"분당구\",\"keyword\":\"\"}");
        assertAiFailed(service("test-key", 30), "분당 도서관");

        aiAnswer.set("{\"days\":[],\"from\":\"\",\"to\":\"\",\"quick\":[],\"district\":\"\",\"keyword\":\"\"}");
        assertAiFailed(service("test-key", 30), "맛집 추천해줘");
    }

    @Test
    void 키가_없으면_AI를_안_부르고_503() {
        assertAiFailed(service("", 30), "종로 도서관");
        assertThat(aiCalls.get()).isZero();
    }

    @Test
    void 이백자_넘으면_400_AI를_안_부름() {
        assertThatThrownBy(() -> service("test-key", 30).search(new AiSearchRequest("가".repeat(201))))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.SENTENCE_TOO_LONG));
        assertThat(aiCalls.get()).isZero();
    }

    @Test
    void JSON은_conditions와_summary만() {
        String json = mapper.writeValueAsString(service("test-key", 30).search(new AiSearchRequest("평일 저녁 마포")));
        assertThat(json).contains("\"conditions\":{", "\"days\":[", "\"quick\":[]", "\"district\":\"0011\"",
                "\"summary\":");
        assertThat(json).doesNotContain("mode", "keywordReason");
    }

    private static District district(String code, String name, int sortOrder) {
        try {
            Constructor<District> c = District.class.getDeclaredConstructor();
            c.setAccessible(true);
            District d = c.newInstance();
            ReflectionTestUtils.setField(d, "code", code);
            ReflectionTestUtils.setField(d, "name", name);
            ReflectionTestUtils.setField(d, "sortOrder", sortOrder);
            return d;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
