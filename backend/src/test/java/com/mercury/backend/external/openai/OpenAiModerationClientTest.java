package com.mercury.backend.external.openai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.usage.repository.ApiUsageDailyRepository;
import com.mercury.backend.usage.service.ApiUsageService;
import com.sun.net.httpserver.HttpServer;

import tools.jackson.databind.json.JsonMapper;

/*
 * [6.7] Moderation 호출부: 테스트 안에서 가짜 OpenAI 서버(JDK HttpServer)를 띄워 확인 (7.1 OpenAiClientTest와 같은 방법)
 * 가짜 서버가 돌려주는 답 = 11/12 수빈이 Postman으로 받은 진짜 응답 (test/resources/samples/openai/, docs/data-samples/openai/와 같은 파일)
 */
class OpenAiModerationClientTest {

    private HttpServer server;
    private final AtomicReference<String> answer = new AtomicReference<>();
    private final AtomicReference<Integer> status = new AtomicReference<>(200);
    private final AtomicReference<Integer> sleepMillis = new AtomicReference<>(0);
    private final AtomicReference<String> receivedAuth = new AtomicReference<>();
    private final AtomicReference<String> receivedBody = new AtomicReference<>();
    private final ApiUsageDailyRepository usageRepository = mock(ApiUsageDailyRepository.class);

    private static String sample(String name) throws IOException {
        try (InputStream in = OpenAiModerationClientTest.class.getResourceAsStream("/samples/openai/" + name)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @BeforeEach
    void startFakeOpenAi() throws IOException {
        answer.set(sample("moderation_image_dataurl_ok.json"));
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/moderations", exchange -> {
            receivedAuth.set(exchange.getRequestHeaders().getFirst("Authorization"));
            receivedBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            try {
                Thread.sleep(sleepMillis.get());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            byte[] bytes = answer.get().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status.get(), bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private OpenAiModerationClient client(String key, int timeoutSeconds) {
        ApiUsageService usage = new ApiUsageService(usageRepository, Clock.system(ZoneId.of("Asia/Seoul")), 400, 100, 500, 2500, 30000, 450);
        return new OpenAiModerationClient(JsonMapper.builder().build(), usage, key, timeoutSeconds,
                "http://127.0.0.1:" + server.getAddress().getPort());
    }

    @Test
    void 통과한_사진() {
        ModerationResult r = client("sk-test", 5).checkImage(new byte[] { 1, 2, 3 }, "image/jpeg");

        assertThat(r.flagged()).isFalse();
        assertThat(r.flaggedCategories()).isEmpty();
        assertThat(receivedAuth.get()).isEqualTo("Bearer sk-test");
        // [1,2,3]을 base64로 바꾸면 "AQID"
        assertThat(receivedBody.get()).contains("\"model\":\"omni-moderation-latest\"", "\"type\":\"image_url\"",
                "data:image/jpeg;base64,AQID");
    }

    @Test
    void 막힌_사진은_flagged와_걸린_종류() throws IOException {
        answer.set(sample("moderation_image_url_flagged.json"));   // violence: true
        ModerationResult r = client("sk-test", 5).checkImage(new byte[] { 1 }, "image/jpeg");

        assertThat(r.flagged()).isTrue();
        assertThat(r.flaggedCategories()).containsExactly("violence");
    }

    @Test
    void 부를_때마다_MODERATION을_센다() {
        client("sk-test", 5).checkImage(new byte[] { 1 }, "image/jpeg");
        verify(usageRepository).increase(eq("MODERATION"), any(), any());
    }

    @Test
    void 키가_막히면_403_그대로가_아니라_502() throws IOException {
        answer.set(sample("error_403_forbidden.json"));
        status.set(403);
        assertThatThrownBy(() -> client("sk-test", 5).checkImage(new byte[] { 1 }, "image/jpeg"))
                .extracting("errorCode").isEqualTo(ErrorCode.EXTERNAL_API_ERROR);
    }

    @Test
    void 시간_초과도_502() {
        sleepMillis.set(2_000);
        assertThatThrownBy(() -> client("sk-test", 1).checkImage(new byte[] { 1 }, "image/jpeg"))
                .extracting("errorCode").isEqualTo(ErrorCode.EXTERNAL_API_ERROR);
    }

    @Test
    void 응답을_못_읽거나_results가_없으면_502() {
        answer.set("not json");
        assertThatThrownBy(() -> client("sk-test", 5).checkImage(new byte[] { 1 }, "image/jpeg"))
                .extracting("errorCode").isEqualTo(ErrorCode.EXTERNAL_API_ERROR);
        answer.set("{\"results\":[]}");
        assertThatThrownBy(() -> client("sk-test", 5).checkImage(new byte[] { 1 }, "image/jpeg"))
                .extracting("errorCode").isEqualTo(ErrorCode.EXTERNAL_API_ERROR);
    }

    @Test
    void 키가_없으면_부르지도_세지도_않고_502() {
        assertThatThrownBy(() -> client("", 5).checkImage(new byte[] { 1 }, "image/jpeg"))
                .extracting("errorCode").isEqualTo(ErrorCode.EXTERNAL_API_ERROR);
        assertThat(receivedBody.get()).isNull();
        verify(usageRepository, never()).increase(any(), any(), any());
    }
}
