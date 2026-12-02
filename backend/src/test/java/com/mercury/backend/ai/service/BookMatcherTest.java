package com.mercury.backend.ai.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.mercury.backend.ai.dto.AiBookPick;
import com.mercury.backend.external.kakao.KakaoBookClient;
import com.mercury.backend.usage.repository.ApiUsageDailyRepository;
import com.mercury.backend.usage.service.ApiUsageService;
import com.sun.net.httpserver.HttpServer;

import tools.jackson.databind.json.JsonMapper;

/*
 * [7.1] 7~8권을 카카오로 동시에 확인 (가짜 카카오 서버로)
 * "아몬드" = 있음, "없는책" = 결과 0, "오류책" = 카카오 500 → 그 책만 버리고 나머지는 계속
 */
class BookMatcherTest {

    private HttpServer server;
    private BookMatcher matcher;

    @BeforeEach
    void startFakeKakao() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v3/search/book", exchange -> {
            String query = URLDecoder.decode(exchange.getRequestURI().getRawQuery(), StandardCharsets.UTF_8);
            int status = 200;
            String body = "{\"documents\":[]}";
            if (query.contains("query=아몬드")) {
                body = """
                        {"documents":[{"title":"아몬드","authors":["손원평"],"publisher":"창비",
                          "thumbnail":"https://img/1.jpg","contents":"소개","isbn":"8936434268 9788936434267"}]}
                        """;
            } else if (query.contains("query=오류책")) {
                status = 500;
            }
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
        server.start();
        ApiUsageService usage = new ApiUsageService(mock(ApiUsageDailyRepository.class), Clock.systemDefaultZone(),
                400, 100, 500, 2500, 30000, 450);                     // [7.4] 카카오도 몫을 세요 (가짜 저장소)
        KakaoBookClient kakao = new KakaoBookClient(JsonMapper.builder().build(), usage, "test-key",
                "http://127.0.0.1:" + server.getAddress().getPort());
        matcher = new BookMatcher(kakao);
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void 책마다_통과_또는_버린_이유_AI_순서_그대로() {
        List<BookMatcher.Verdict> v = matcher.match(List.of(
                new AiBookPick("오류책", "누구", "소설", "이유1"),
                new AiBookPick("아몬드", "손원평", "소설", "이유2"),
                new AiBookPick("없는책", "누구", "소설", "이유3")));

        assertThat(v).extracting(x -> x.pick().title()).containsExactly("오류책", "아몬드", "없는책");
        assertThat(v.get(0).reason()).isEqualTo("카카오 오류");
        assertThat(v.get(1).passed()).isTrue();
        assertThat(v.get(1).doc().isbn13()).isEqualTo("9788936434267");
        assertThat(v.get(2).reason()).isEqualTo("카카오에 없음");
    }
}
