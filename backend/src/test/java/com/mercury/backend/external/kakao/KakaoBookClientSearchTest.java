package com.mercury.backend.external.kakao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.mercury.backend.global.config.TimeConfig;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.usage.domain.ApiName;
import com.mercury.backend.usage.repository.ApiUsageDailyRepository;
import com.mercury.backend.usage.repository.TodayUsage;
import com.mercury.backend.usage.service.ApiUsageService;
import com.sun.net.httpserver.HttpServer;

import tools.jackson.databind.json.JsonMapper;

/*
 * [BOOK-06] 카카오 제목·저자 검색 searchBooks
 * 가짜 카카오 = 이 PC 안의 작은 HTTP 서버 (7.4 KakaoBookClientLimitTest와 같은 방법)
 * 받은 주소(lastQuery)를 남겨 두고 "카카오에 무엇을 보냈나"를 확인해요
 */
class KakaoBookClientSearchTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 3, 16, 40);
    private static final LocalDate TODAY = NOW.toLocalDate();

    // 진짜 응답 모양을 줄인 것 (docs/data-samples/kakao/book_search_mosun_total230.json)
    private static final String TWO_BOOKS = """
            {"documents":[
              {"authors":["양귀자"],"isbn":"8998441012 9788998441012","publisher":"쓰다","title":"모순",
               "thumbnail":"https://search1.kakaocdn.net/a.jpg","price":13000},
              {"authors":["양귀자"],"isbn":"8998441020 9788998441029","publisher":"쓰다","title":"모순(큰글자)",
               "thumbnail":""}],
             "meta":{"is_end":false,"pageable_count":230,"total_count":230}}
            """;

    private final ApiUsageDailyRepository repository = mock(ApiUsageDailyRepository.class);
    private volatile int status = 200;
    private volatile String reply = TWO_BOOKS;
    private volatile String lastQuery;          // 가짜 카카오가 받은 주소 ? 뒤 (글자 그대로 풀어서)
    private volatile String lastAuth;           // 가짜 카카오가 받은 Authorization 헤더
    private HttpServer server;
    private KakaoBookClient client;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            String raw = exchange.getRequestURI().getRawQuery();
            lastQuery = raw == null ? "" : URLDecoder.decode(raw, StandardCharsets.UTF_8);
            lastAuth = exchange.getRequestHeaders().getFirst("Authorization");
            byte[] bytes = reply.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json;charset=UTF-8");
            exchange.sendResponseHeaders(status, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
        server.start();

        // 오늘 KAKAO_BOOK 줄: 이미 5번 부름, 안 멈춤 (7.4 보정: 저장소가 값 TodayUsage로 읽어 줘요)
        when(repository.findToday(ApiName.KAKAO_BOOK, TODAY)).thenReturn(Optional.of(new TodayUsage(5, null)));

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
    void target_없이_쪽_번호와_크기를_보낸다() {
        client.searchBooks("한강 소년", 2, 20);

        assertThat(lastQuery).contains("query=한강 소년").contains("page=2").contains("size=20");
        assertThat(lastQuery).doesNotContain("target");          // 제목·저자·출판사 어디든
        assertThat(lastAuth).isEqualTo("KakaoAK test-key");
    }

    @Test
    void 책_목록과_meta를_읽는다() {
        KakaoBookPage page = client.searchBooks("모순", 1, 20);

        assertThat(page.docs()).hasSize(2);
        assertThat(page.docs().get(0).isbn13()).isEqualTo("9788998441012");
        assertThat(page.pageableCount()).isEqualTo(230);
        assertThat(page.end()).isFalse();
    }

    @Test
    void 검색_한_번에_KAKAO_BOOK_1() {
        client.searchBooks("모순", 1, 20);
        verify(repository).increase("KAKAO_BOOK", TODAY, 30000);   // 7.4 몫 세기를 그대로 타요
    }

    @Test
    void 오늘_멈춘_날이면_카카오에_안_보내고_실패() {
        when(repository.findToday(ApiName.KAKAO_BOOK, TODAY))     // 아까 -10을 받아 멈춘 날
                .thenReturn(Optional.of(new TodayUsage(6, NOW.minusHours(1))));

        assertThatThrownBy(() -> client.searchBooks("모순", 1, 20)).isInstanceOf(BusinessException.class);
        assertThat(lastQuery).isNull();                            // 요청이 아예 안 나감
    }

    @Test
    void 결과_0권() {
        reply = "{\"documents\":[],\"meta\":{\"is_end\":true,\"pageable_count\":0,\"total_count\":0}}";

        KakaoBookPage page = client.searchBooks("ㅁㄴㅇㄹ", 1, 20);

        assertThat(page.docs()).isEmpty();
        assertThat(page.pageableCount()).isZero();
        assertThat(page.end()).isTrue();
    }

    @Test
    void meta가_없으면_0권_마지막_쪽으로() {
        KakaoBookPage page = client.parsePage("{\"documents\":[]}");

        assertThat(page.pageableCount()).isZero();
        assertThat(page.end()).isTrue();                           // 더 보기를 안 띄우는 쪽
    }

    @Test
    void 진짜_응답_파일의_meta() throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/samples/kakao_book_editions.json")) {
            KakaoBookPage page = client.parsePage(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            assertThat(page.docs()).hasSize(10);
            assertThat(page.pageableCount()).isEqualTo(35);
            assertThat(page.end()).isFalse();
        }
    }

    @Test
    void 키가_없으면_부르지_않는다() {
        KakaoBookClient noKey = new KakaoBookClient(JsonMapper.builder().build(), null, "",
                "http://127.0.0.1:" + server.getAddress().getPort());

        assertThatThrownBy(() -> noKey.searchBooks("모순", 1, 20)).isInstanceOf(IllegalStateException.class);
        assertThat(lastQuery).isNull();
    }
}
