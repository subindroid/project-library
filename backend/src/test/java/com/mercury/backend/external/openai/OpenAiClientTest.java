package com.mercury.backend.external.openai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;

import tools.jackson.databind.json.JsonMapper;

/*
 * [7.1] OpenAI 호출부: 진짜 OpenAI 대신 이 테스트 안에서 작은 가짜 서버(JDK HttpServer)를 띄워서 확인
 * (키·돈 없이, 시간 초과·429·거절·잘림을 일부러 만들어 볼 수 있어요)
 */
class OpenAiClientTest {

    private static final Map<String, Object> SCHEMA = Map.of("type", "object");
    private static final String OK_BODY = """
            {"choices":[{"message":{"content":"{\\"books\\":[]}","refusal":null},"finish_reason":"stop"}],
             "usage":{"prompt_tokens":812,"completion_tokens":2756}}
            """;

    private HttpServer server;
    private final AtomicReference<String> answer = new AtomicReference<>(OK_BODY);
    private final AtomicReference<Integer> status = new AtomicReference<>(200);
    private final AtomicReference<Integer> sleepMillis = new AtomicReference<>(0);
    private final AtomicReference<String> receivedAuth = new AtomicReference<>();
    private final AtomicReference<String> receivedBody = new AtomicReference<>();

    @BeforeEach
    void startFakeOpenAi() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);    // 0 = 빈 포트 아무거나
        server.createContext("/v1/chat/completions", exchange -> {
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

    private OpenAiClient client(String key, int timeoutSeconds, String effort) {
        return new OpenAiClient(JsonMapper.builder().build(), key, "gpt-test", timeoutSeconds, effort,
                "http://127.0.0.1:" + server.getAddress().getPort());
    }

    @Test
    void 성공하면_JSON_글자와_토큰_수() {
        OpenAiChatResult r = client("sk-test", 5, "").chatJson("규칙", "요청", "book_recommendation", SCHEMA);
        assertThat(r.content()).isEqualTo("{\"books\":[]}");
        assertThat(r.promptTokens()).isEqualTo(812);
        assertThat(r.completionTokens()).isEqualTo(2756);
        assertThat(receivedAuth.get()).isEqualTo("Bearer sk-test");
        assertThat(receivedBody.get()).contains("\"model\":\"gpt-test\"", "\"strict\":true", "\"json_schema\"")
                .doesNotContain("reasoning_effort");                       // 빈칸이면 안 보냄
    }

    @Test
    void 추론_정도를_정하면_같이_보냄() {
        client("sk-test", 5, "low").chatJson("규칙", "요청", "book_recommendation", SCHEMA);
        assertThat(receivedBody.get()).contains("\"reasoning_effort\":\"low\"");
    }

    @Test
    void 시간_초과는_예외() {
        sleepMillis.set(2_000);
        assertThatThrownBy(() -> client("sk-test", 1, "").chatJson("규칙", "요청", "x", SCHEMA))
                .isInstanceOf(OpenAiException.class).hasMessageContaining("시간 초과");
    }

    @Test
    void HTTP_오류는_상태_코드와_함께() {
        status.set(429);
        answer.set("{\"error\":{\"message\":\"Rate limit reached\"}}");
        assertThatThrownBy(() -> client("sk-test", 5, "").chatJson("규칙", "요청", "x", SCHEMA))
                .isInstanceOf(OpenAiException.class).hasMessageContaining("HTTP 429");
    }

    @Test
    void 거절_잘림_빈답은_예외() {
        OpenAiClient c = client("sk-test", 5, "");
        answer.set("{\"choices\":[{\"message\":{\"content\":null,\"refusal\":\"I can't\"},\"finish_reason\":\"stop\"}]}");
        assertThatThrownBy(() -> c.chatJson("규칙", "요청", "x", SCHEMA)).hasMessageContaining("거절");
        answer.set("{\"choices\":[{\"message\":{\"content\":\"{\\\"bo\",\"refusal\":null},\"finish_reason\":\"length\"}]}");
        assertThatThrownBy(() -> c.chatJson("규칙", "요청", "x", SCHEMA)).hasMessageContaining("잘림");
        answer.set("{\"choices\":[]}");
        assertThatThrownBy(() -> c.chatJson("규칙", "요청", "x", SCHEMA)).hasMessageContaining("비어");
    }

    @Test
    void 이번_호출만_시간을_줄이면_그_시간에_끊김() {
        sleepMillis.set(2_000);
        OpenAiClient c = client("sk-test", 5, "");                          // 설정값은 5초
        ChatOptions oneSecond = new ChatOptions(Duration.ofSeconds(1), null);
        assertThatThrownBy(() -> c.chatJson("규칙", "요청", "x", SCHEMA, oneSecond))
                .isInstanceOf(OpenAiException.class).hasMessageContaining("시간 초과");
        sleepMillis.set(0);
        assertThat(c.chatJson("규칙", "요청", "x", SCHEMA).content()).isEqualTo("{\"books\":[]}");   // 옛 방법은 그대로
    }

    @Test
    void 이번_호출만_추론_정도를_바꿈() {
        OpenAiClient c = client("sk-test", 5, "medium");
        c.chatJson("규칙", "요청", "x", SCHEMA, new ChatOptions(null, "low"));
        assertThat(receivedBody.get()).contains("\"reasoning_effort\":\"low\"");
        c.chatJson("규칙", "요청", "x", SCHEMA, ChatOptions.DEFAULT);              // null = 설정값
        assertThat(receivedBody.get()).contains("\"reasoning_effort\":\"medium\"");
    }

    @Test
    void 키가_없으면_부르지도_않음() {
        assertThatThrownBy(() -> client("", 5, "").chatJson("규칙", "요청", "x", SCHEMA))
                .isInstanceOf(OpenAiException.class).hasMessageContaining("키");
        assertThat(receivedBody.get()).isNull();
    }
}
