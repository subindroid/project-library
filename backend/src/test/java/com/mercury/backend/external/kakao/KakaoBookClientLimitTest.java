package com.mercury.backend.external.kakao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

import com.mercury.backend.global.config.TimeConfig;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.usage.domain.ApiName;
import com.mercury.backend.usage.domain.ApiUsageDaily;
import com.mercury.backend.usage.repository.ApiUsageDailyRepository;
import com.mercury.backend.usage.service.ApiUsageService;
import com.sun.net.httpserver.HttpServer;

import tools.jackson.databind.json.JsonMapper;

/*
 * [7.4] 카카오 책 검색: 부를 때마다 KAKAO_BOOK +1, 한도 초과(-10)면 그날 멈춤 (NFR-10 ⑤⑦)
 * 가짜 카카오 = 이 PC 안의 작은 HTTP 서버. status·reply를 바꿔 가며 카카오 답을 흉내 내요
 */
class KakaoBookClientLimitTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 3, 16, 40);
    private static final LocalDate TODAY = NOW.toLocalDate();
    private static final String OK_BODY = "{\"documents\":[],\"meta\":{\"total_count\":0}}";

    private final ApiUsageDailyRepository repository = mock(ApiUsageDailyRepository.class);
    private final AtomicInteger hits = new AtomicInteger();
    private volatile int status = 200;               // 가짜 카카오가 줄 HTTP 상태
    private volatile String reply = OK_BODY;         // 가짜 카카오가 줄 본문
    private HttpServer server;
    private KakaoBookClient client;
    private ApiUsageDaily kakaoRow;                  // 오늘 KAKAO_BOOK 줄 (이미 5번 부른 상태)

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            hits.incrementAndGet();
            byte[] bytes = reply.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json;charset=UTF-8");
            exchange.sendResponseHeaders(status, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
        server.start();

        kakaoRow = BeanUtils.instantiateClass(ApiUsageDaily.class);
        ReflectionTestUtils.setField(kakaoRow, "apiName", ApiName.KAKAO_BOOK);
        ReflectionTestUtils.setField(kakaoRow, "usageDate", TODAY);
        ReflectionTestUtils.setField(kakaoRow, "callCount", 5);
        when(repository.findByApiNameAndUsageDate(ApiName.KAKAO_BOOK, TODAY)).thenReturn(Optional.of(kakaoRow));

        Clock clock = Clock.fixed(NOW.atZone(TimeConfig.SEOUL).toInstant(), TimeConfig.SEOUL);
        ApiUsageService usage = new ApiUsageService(repository, clock, 400, 100, 500, 2500, 30000, 450);
        client = new KakaoBookClient(JsonMapper.builder().build(), usage, "test-key",
                "http://127.0.0.1:" + server.getAddress().getPort());
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void 부를_때마다_KAKAO_BOOK_1() {
        assertThat(client.searchByTitle("모순", 10)).isEmpty();
        verify(repository).increase("KAKAO_BOOK", TODAY, 30000);
    }

    @Test
    void 마이너스10이면_그날_멈추고_다음_요청은_카카오에_안_보낸다() {
        status = 400;
        reply = "{\"code\":-10,\"msg\":\"API limit has been exceeded.\"}";

        assertThatThrownBy(() -> client.searchByTitle("모순", 10)).isInstanceOf(BusinessException.class);
        assertThat(kakaoRow.getStoppedAt()).isEqualTo(NOW);          // 오늘 멈춤이 남음

        status = 200;                                                // 카카오가 다시 된다고 해도
        reply = OK_BODY;
        assertThatThrownBy(() -> client.findByIsbn("9788998441012")).isInstanceOf(BusinessException.class);
        assertThat(hits.get()).isEqualTo(1);                         // 두 번째는 요청이 안 나감
    }

    @Test
    void 키_오류_401은_이번만_실패하고_멈추지_않는다() {
        status = 401;
        reply = "{\"errorType\":\"AccessDeniedError\",\"message\":\"wrong appKey(00000) format\"}";

        assertThatThrownBy(() -> client.searchByTitle("모순", 10)).isInstanceOf(BusinessException.class);
        assertThat(kakaoRow.getStoppedAt()).isNull();

        status = 200;
        reply = OK_BODY;
        assertThat(client.searchByTitle("모순", 10)).isEmpty();      // 다음 요청은 그대로 나가요
        assertThat(hits.get()).isEqualTo(2);
    }

    @Test
    void 한도_초과로_보는_답_모양() {
        assertThat(client.isQuotaExceeded(400, "{\"code\":-10,\"msg\":\"API limit has been exceeded.\"}")).isTrue();
        assertThat(client.isQuotaExceeded(429, "")).isTrue();
        assertThat(client.isQuotaExceeded(400,
                "{\"errorType\":\"RequestThrottled\",\"message\":\"API limit has been exceeded.\"}")).isTrue();
    }

    @Test
    void 한도_초과가_아닌_답_모양() {
        assertThat(client.isQuotaExceeded(401,
                "{\"errorType\":\"AccessDeniedError\",\"message\":\"wrong appKey(00000) format\"}")).isFalse();
        assertThat(client.isQuotaExceeded(400, "{\"code\":-2,\"msg\":\"bad parameter\"}")).isFalse();
        assertThat(client.isQuotaExceeded(500, "")).isFalse();
        assertThat(client.isQuotaExceeded(400, "<html>Bad Request</html>")).isFalse();
    }
}
