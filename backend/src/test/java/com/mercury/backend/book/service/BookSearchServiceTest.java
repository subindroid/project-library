package com.mercury.backend.book.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.mercury.backend.book.dto.BookSearchResponse;
import com.mercury.backend.external.kakao.KakaoBookClient;
import com.mercury.backend.global.config.TimeConfig;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.usage.domain.ApiName;
import com.mercury.backend.usage.repository.ApiUsageDailyRepository;
import com.mercury.backend.usage.repository.TodayUsage;
import com.mercury.backend.usage.service.ApiUsageService;
import com.sun.net.httpserver.HttpServer;

import tools.jackson.databind.json.JsonMapper;

/*
 * [BOOK-06] 제목·저자 책 검색 서비스
 * 진짜 KakaoBookClient + 가짜 카카오 서버 (Mockito는 인터페이스인 저장소에만, 11/13 규칙)
 */
class BookSearchServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 3, 16, 40);
    private static final LocalDate TODAY = NOW.toLocalDate();

    // 4권: ① 보통 ② 같은 ISBN 한 번 더 ③ ISBN 없음(전자책 코드) ④ 저자 2명 + 표지·출판사 빈칸
    private static final String FOUR_DOCS = """
            {"documents":[
              {"authors":["양귀자"],"isbn":"8998441012 9788998441012","publisher":"쓰다","title":"모순",
               "thumbnail":"https://search1.kakaocdn.net/a.jpg"},
              {"authors":["양귀자"],"isbn":"9788998441012","publisher":"쓰다","title":"모순",
               "thumbnail":"https://search1.kakaocdn.net/a.jpg"},
              {"authors":["양귀자"],"isbn":" 480D160102530","publisher":"쓰다","title":"모순(전자책)","thumbnail":""},
              {"authors":["가 작가","나 작가"],"isbn":"9791190000000","publisher":"","title":"모순의 철학",
               "thumbnail":""}],
             "meta":{"is_end":false,"pageable_count":230,"total_count":230}}
            """;

    private final ApiUsageDailyRepository repository = mock(ApiUsageDailyRepository.class);
    private final AtomicInteger hits = new AtomicInteger();
    private volatile int status = 200;
    private volatile String reply = FOUR_DOCS;
    private volatile String lastQuery;
    private HttpServer server;
    private String base;
    private ApiUsageService usage;
    private BookSearchService service;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            hits.incrementAndGet();
            String raw = exchange.getRequestURI().getRawQuery();
            lastQuery = raw == null ? "" : URLDecoder.decode(raw, StandardCharsets.UTF_8);
            byte[] bytes = reply.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json;charset=UTF-8");
            exchange.sendResponseHeaders(status, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
        server.start();
        base = "http://127.0.0.1:" + server.getAddress().getPort();

        // 오늘 KAKAO_BOOK 줄: 이미 5번 부름, 안 멈춤 (7.4 보정: 저장소가 값 TodayUsage로 읽어 줘요)
        when(repository.findToday(ApiName.KAKAO_BOOK, TODAY)).thenReturn(Optional.of(new TodayUsage(5, null)));

        Clock clock = Clock.fixed(NOW.atZone(TimeConfig.SEOUL).toInstant(), TimeConfig.SEOUL);
        usage = new ApiUsageService(repository, clock, 400, 100, 500, 2500, 30000, 450);
        service = new BookSearchService(new KakaoBookClient(JsonMapper.builder().build(), usage, "test-key", base));
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    /* BusinessException의 ErrorCode 꺼내기 */
    private static ErrorCode codeOf(Throwable e) {
        return ((BusinessException) e).getErrorCode();
    }

    // ---------- 입력 검사 (카카오를 안 불러요) ----------

    @Test
    void 검색어가_없거나_빈칸뿐이면_400() {
        for (String q : new String[] { null, "", "   ", "　" }) {      // 　 = 전각 빈칸
            assertThatThrownBy(() -> service.search(q, null, null))
                    .satisfies(e -> assertThat(codeOf(e)).isEqualTo(ErrorCode.INVALID_INPUT));
        }
        assertThat(hits.get()).isZero();
    }

    @Test
    void 검색어_100자까지는_되고_101자는_400() {
        service.search("가".repeat(100), null, null);
        assertThatThrownBy(() -> service.search("가".repeat(101), null, null))
                .satisfies(e -> assertThat(codeOf(e)).isEqualTo(ErrorCode.INVALID_INPUT));
        assertThat(hits.get()).isEqualTo(1);
    }

    @Test
    void page는_0부터_49까지() {
        assertThatThrownBy(() -> service.search("모순", -1, null)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.search("모순", 50, null)).isInstanceOf(BusinessException.class);
        assertThat(hits.get()).isZero();
    }

    @Test
    void size는_1부터_50까지() {
        assertThatThrownBy(() -> service.search("모순", null, 0)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.search("모순", null, 51)).isInstanceOf(BusinessException.class);
        assertThat(hits.get()).isZero();
    }

    // ---------- 카카오에 보내는 값 ----------

    @Test
    void 기본값_page0_size20이면_카카오에는_1쪽_20개() {
        service.search("  모순  ", null, null);
        assertThat(lastQuery).contains("query=모순&").contains("page=1").contains("size=20");
    }

    @Test
    void 우리_page2는_카카오_3쪽() {
        service.search("모순", 2, 10);
        assertThat(lastQuery).contains("page=3").contains("size=10");
    }

    // ---------- 응답 모양 ----------

    @Test
    void ISBN_없는_책은_빼고_같은_ISBN은_한_번만() {
        BookSearchResponse res = service.search("모순", null, null);

        assertThat(res.items()).extracting(BookSearchResponse.Item::isbn13)
                .containsExactly("9788998441012", "9791190000000");          // 카카오 순서 그대로
    }

    @Test
    void 한_줄_모양() {
        BookSearchResponse res = service.search(" 모순 ", null, null);

        BookSearchResponse.Item first = res.items().get(0);
        assertThat(first.title()).isEqualTo("모순");
        assertThat(first.author()).isEqualTo("양귀자");
        assertThat(first.publisher()).isEqualTo("쓰다");
        assertThat(first.coverUrl()).isEqualTo("https://search1.kakaocdn.net/a.jpg");

        BookSearchResponse.Item last = res.items().get(1);
        assertThat(last.author()).isEqualTo("가 작가, 나 작가");               // 저자 2명
        assertThat(last.publisher()).isNull();                               // "" → null
        assertThat(last.coverUrl()).isNull();                                // 표지 없음 → 화면 기본 표지

        assertThat(res.query()).isEqualTo("모순");                           // 앞뒤 빈칸 지운 값
        assertThat(res.page()).isZero();
        assertThat(res.size()).isEqualTo(20);
        assertThat(res.totalCount()).isEqualTo(230);
        assertThat(res.hasNext()).isTrue();
    }

    @Test
    void 마지막_쪽이면_hasNext_false() {
        reply = "{\"documents\":[],\"meta\":{\"is_end\":true,\"pageable_count\":0,\"total_count\":0}}";

        BookSearchResponse res = service.search("ㅁㄴㅇㄹ", null, null);

        assertThat(res.items()).isEmpty();                                   // 화면: "검색 결과가 없어요"
        assertThat(res.totalCount()).isZero();
        assertThat(res.hasNext()).isFalse();
    }

    @Test
    void 쪽_49는_카카오가_더_있다고_해도_hasNext_false() {
        BookSearchResponse res = service.search("모순", 49, null);
        assertThat(lastQuery).contains("page=50");
        assertThat(res.hasNext()).isFalse();
    }

    // ---------- 실패 ----------

    @Test
    void 카카오가_실패하면_502() {
        status = 500;
        reply = "{}";
        assertThatThrownBy(() -> service.search("모순", null, null))
                .satisfies(e -> assertThat(codeOf(e)).isEqualTo(ErrorCode.EXTERNAL_API_ERROR));
    }

    @Test
    void 오늘_카카오가_멈춘_날이면_502이고_카카오에_안_보낸다() {
        when(repository.findToday(ApiName.KAKAO_BOOK, TODAY))     // 아까 -10을 받아 멈춘 날
                .thenReturn(Optional.of(new TodayUsage(6, NOW.minusHours(1))));
        assertThatThrownBy(() -> service.search("모순", null, null))
                .satisfies(e -> assertThat(codeOf(e)).isEqualTo(ErrorCode.EXTERNAL_API_ERROR));
        assertThat(hits.get()).isZero();
    }

    @Test
    void 카카오_키가_없으면_502이고_카카오에_안_보낸다() {
        BookSearchService noKey = new BookSearchService(
                new KakaoBookClient(JsonMapper.builder().build(), usage, "", base));
        assertThatThrownBy(() -> noKey.search("모순", null, null))
                .satisfies(e -> assertThat(codeOf(e)).isEqualTo(ErrorCode.EXTERNAL_API_ERROR));
        assertThat(hits.get()).isZero();
    }
}
