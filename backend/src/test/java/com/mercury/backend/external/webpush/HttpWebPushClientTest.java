package com.mercury.backend.external.webpush;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.interfaces.ECPublicKey;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpServer;

/*
 * [7.5] 3단계: 진짜 HTTP로 보내 보기 (내 컴퓨터 안에 가짜 푸시 서버를 띄움, 인터넷 안 씀)
 * 가짜 서버가 받은 헤더·몸통을 들고 있다가, 테스트가 "브라우저처럼 열어서" 원래 JSON인지 확인
 */
class HttpWebPushClientTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-01T00:00:00Z"), ZoneId.of("Asia/Seoul"));
    private static final byte[] AUTH = EcKeys.decode("tBHItJI5svbpez7KI4CCXg");

    private HttpServer server;
    private final AtomicInteger status = new AtomicInteger(201);
    private final AtomicInteger calls = new AtomicInteger();
    private final AtomicReference<Headers> headers = new AtomicReference<>();
    private final AtomicReference<byte[]> body = new AtomicReference<>();

    private final KeyPair ua = TestKeys.newPair();         // 가짜 브라우저 키
    private final KeyPair vapid = TestKeys.newPair();      // 우리 서버 VAPID 키

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/push", exchange -> {
            calls.incrementAndGet();
            headers.set(exchange.getRequestHeaders());
            body.set(exchange.getRequestBody().readAllBytes());
            exchange.sendResponseHeaders(status.get(), -1);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private WebPushTarget target() {
        return new WebPushTarget("http://127.0.0.1:" + server.getAddress().getPort() + "/push/abc",
                EcKeys.encode(EcKeys.toRaw((ECPublicKey) ua.getPublic())), EcKeys.encode(AUTH));
    }

    private HttpWebPushClient client(boolean enabled) {
        VapidKeys keys = enabled
                ? new VapidKeys(TestKeys.publicText(vapid), TestKeys.privateText(vapid), "mailto:no-reply@seoro-library.kr")
                : new VapidKeys("", "", "mailto:no-reply@seoro-library.kr");
        return new HttpWebPushClient(keys, CLOCK);
    }

    @Test
    void 받으면_SENT이고_헤더와_잠근_몸통이_맞다() throws Exception {
        String json = "{\"title\":\"서로\",\"body\":\"새 행사\",\"url\":\"/events/1\",\"tag\":\"event-lib-1\"}";

        WebPushResult r = client(true).send(target(), json.getBytes(StandardCharsets.UTF_8), 86400);

        assertThat(r).isEqualTo(WebPushResult.SENT);
        Headers h = headers.get();
        assertThat(h.getFirst("Content-Encoding")).isEqualTo("aes128gcm");
        assertThat(h.getFirst("Content-Type")).isEqualTo("application/octet-stream");
        assertThat(h.getFirst("TTL")).isEqualTo("86400");
        assertThat(h.getFirst("Urgency")).isEqualTo("normal");
        assertThat(h.getFirst("Authorization")).startsWith("vapid t=").endsWith(", k=" + TestKeys.publicText(vapid));
        assertThat(new String(PushDecrypt.open(body.get(), ua, AUTH), StandardCharsets.UTF_8)).isEqualTo(json);
    }

    @Test
    void 구독이_끝났다는_410과_404는_GONE() {
        status.set(410);
        assertThat(client(true).send(target(), "{}".getBytes(), 60)).isEqualTo(WebPushResult.GONE);
        status.set(404);
        assertThat(client(true).send(target(), "{}".getBytes(), 60)).isEqualTo(WebPushResult.GONE);
    }

    @Test
    void 그_밖의_오류는_FAILED() {
        status.set(500);
        assertThat(client(true).send(target(), "{}".getBytes(), 60)).isEqualTo(WebPushResult.FAILED);
        status.set(403);   // VAPID 키가 구독 때와 다름
        assertThat(client(true).send(target(), "{}".getBytes(), 60)).isEqualTo(WebPushResult.FAILED);
        status.set(429);   // 너무 많이 보냄
        assertThat(client(true).send(target(), "{}".getBytes(), 60)).isEqualTo(WebPushResult.FAILED);
    }

    @Test
    void 연결이_안_되면_FAILED() {
        WebPushTarget t = target();
        server.stop(0);
        assertThat(client(true).send(t, "{}".getBytes(), 60)).isEqualTo(WebPushResult.FAILED);
    }

    @Test
    void 키가_없으면_보내지도_않고_FAILED() {
        assertThat(client(false).isEnabled()).isFalse();
        assertThat(client(false).send(target(), "{}".getBytes(), 60)).isEqualTo(WebPushResult.FAILED);
        assertThat(calls.get()).isZero();
    }

    @Test
    void 구독_키가_이상하면_보내지_않고_FAILED() {
        WebPushTarget broken = new WebPushTarget(target().endpoint(), "AAAA", EcKeys.encode(AUTH));
        assertThat(client(true).send(broken, "{}".getBytes(), 60)).isEqualTo(WebPushResult.FAILED);
        assertThat(calls.get()).isZero();
    }
}
