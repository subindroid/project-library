package com.mercury.backend.external.d4l;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

import com.mercury.backend.global.config.TimeConfig;
import com.mercury.backend.usage.domain.ApiName;
import com.mercury.backend.usage.domain.ApiUsageDaily;
import com.mercury.backend.usage.repository.ApiUsageDailyRepository;
import com.mercury.backend.usage.service.ApiLimitReachedException;
import com.mercury.backend.usage.service.ApiUsageService;
import com.sun.net.httpserver.HttpServer;

import tools.jackson.databind.json.JsonMapper;

/*
 * [7.4] 새벽 수집(인기대출·급상승)도 NARU_BATCH 몫으로 세는지
 * 가짜 정보나루 = 이 PC 안에 띄운 작은 HTTP 서버 (진짜 정보나루는 안 불러요)
 */
class D4lClientBatchTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 3, 3, 30);
    private static final LocalDate TODAY = NOW.toLocalDate();

    private final ApiUsageDailyRepository repository = mock(ApiUsageDailyRepository.class);
    private final AtomicInteger hits = new AtomicInteger();     // 가짜 서버가 요청을 몇 번 받았나
    private HttpServer server;
    private D4lClient client;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            hits.incrementAndGet();
            byte[] bytes = "{\"response\":{\"results\":[]}}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
        server.start();
        Clock clock = Clock.fixed(NOW.atZone(TimeConfig.SEOUL).toInstant(), TimeConfig.SEOUL);
        ApiUsageService usage = new ApiUsageService(repository, clock, 400, 100, 500, 2500, 30000, 450);
        client = new D4lClient(JsonMapper.builder().build(), usage, "test-key",
                "http://127.0.0.1:" + server.getAddress().getPort());
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void 급상승_한_번에_NARU_BATCH_1() {
        assertThat(client.hotTrend(TODAY.minusDays(1))).isEmpty();
        verify(repository).increase("NARU_BATCH", TODAY, 500);
        assertThat(hits.get()).isEqualTo(1);
    }

    @Test
    void 인기대출도_NARU_BATCH로_센다() {
        client.loanItems(TODAY.minusDays(30), TODAY.minusDays(1), Map.of());
        verify(repository).increase(eq("NARU_BATCH"), eq(TODAY), eq(500));
    }

    @Test
    void 수집_몫을_다_쓰면_부르지_않고_ApiLimitReachedException() {
        ApiUsageDaily batch = BeanUtils.instantiateClass(ApiUsageDaily.class);
        ReflectionTestUtils.setField(batch, "apiName", ApiName.NARU_BATCH);
        ReflectionTestUtils.setField(batch, "usageDate", TODAY);
        ReflectionTestUtils.setField(batch, "callCount", 500);
        when(repository.findByApiNameAndUsageDate(ApiName.NARU_BATCH, TODAY)).thenReturn(Optional.of(batch));

        assertThatThrownBy(() -> client.hotTrend(TODAY.minusDays(1))).isInstanceOf(ApiLimitReachedException.class);
        assertThat(hits.get()).isZero();                         // 정보나루에 요청이 안 나갔어요
        verify(repository, never()).increase(anyString(), any(), any());
    }
}
