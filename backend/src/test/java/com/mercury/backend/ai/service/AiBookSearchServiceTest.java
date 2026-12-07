package com.mercury.backend.ai.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.mercury.backend.ai.dto.AiBookSearchRequest;
import com.mercury.backend.ai.dto.AiBookSearchResponse;
import com.mercury.backend.book.domain.Book;
import com.mercury.backend.book.repository.BookRepository;
import com.mercury.backend.book.service.BookDetailService;
import com.mercury.backend.book.service.BookWriter;
import com.mercury.backend.external.kakao.KakaoBookClient;
import com.mercury.backend.external.openai.OpenAiClient;
import com.mercury.backend.global.config.TimeConfig;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.usage.repository.ApiUsageDailyRepository;
import com.mercury.backend.usage.service.ApiUsageService;
import com.sun.net.httpserver.HttpServer;

import tools.jackson.databind.json.JsonMapper;

/*
 * [7.3] AI-04 전체 흐름 (가짜 OpenAI + 가짜 카카오 = 내 PC 안의 작은 서버 하나, 7.1 테스트와 같은 방법)
 * AI가 3권: 아몬드(MATCH, 통과) / 없는책(MATCH, 카카오에 없음) / 완득이(SIMILAR, 통과)
 *   → 잘 맞는 책 [아몬드], 비슷한 책 [완득이]
 */
class AiBookSearchServiceTest {

    private static final Long ME = 7L;
    private static final String AI_ANSWER = """
            {"books":[
              {"title":"아몬드","author":"손원평","kind":"MATCH","reason":"감정을 못 느끼는 소년이 친구를 만나며 변해요."},
              {"title":"없는책","author":"누구","kind":"MATCH","reason":"이유"},
              {"title":"완득이","author":"김려령","kind":"SIMILAR","reason":"서툰 소년의 성장 이야기예요."}]}
            """;

    private final JsonMapper mapper = JsonMapper.builder().build();
    private HttpServer server;
    private final AtomicInteger aiCalls = new AtomicInteger();
    private final AtomicReference<String> aiAnswer = new AtomicReference<>(AI_ANSWER);
    private final AtomicReference<String> receivedBody = new AtomicReference<>();
    private volatile int aiStatus = 200;
    private final BookRepository bookRepository = mock(BookRepository.class);
    private AiBookSearchService service;
    private java.util.function.Function<String, AiBookSearchService> newService;   // [12/2] 추론 정도만 바꿔 만들기

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            aiCalls.incrementAndGet();
            receivedBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            String body = aiStatus != 200 ? "{\"error\":{\"message\":\"server\"}}"
                    : mapper.writeValueAsString(Map.of(
                            "choices", List.of(Map.of("finish_reason", "stop",
                                    "message", Map.of("content", aiAnswer.get()))),
                            "usage", Map.of("prompt_tokens", 200, "completion_tokens", 300)));
            send(exchange, aiStatus, body);
        });
        server.createContext("/v3/search/book", exchange -> {
            String q = URLDecoder.decode(exchange.getRequestURI().getRawQuery(), StandardCharsets.UTF_8);
            String body = "{\"documents\":[]}";
            if (q.contains("query=아몬드")) {
                body = doc("아몬드", "손원평", "8936434268 9788936434267");
            } else if (q.contains("query=완득이")) {
                body = doc("완득이", "김려령", "9788936433673");
            }
            send(exchange, 200, body);
        });
        server.start();
        String base = "http://127.0.0.1:" + server.getAddress().getPort();

        when(bookRepository.findById(any())).thenReturn(Optional.empty());
        when(bookRepository.save(any(Book.class))).thenAnswer(inv -> inv.getArgument(0));

        Clock clock = Clock.fixed(Instant.parse("2026-11-28T05:00:00Z"), TimeConfig.SEOUL);
        ApiUsageService usage = new ApiUsageService(mock(ApiUsageDailyRepository.class), clock, 400, 100, 500, 2500, 30000, 450);
        KakaoBookClient kakao = new KakaoBookClient(mapper, usage, "test-key", base);   // [7.4] 카카오도 몫을 세요
        newService = effort -> new AiBookSearchService(
                new OpenAiClient(mapper, "test-key", "test-model", 50, "", base),
                new BookMatcher(kakao),
                new BookDetailService(bookRepository, null, new BookWriter(bookRepository, null), kakao, null,
                        null, clock),
                usage,
                mapper,
                effort);                                               // [12/2] 책찾기만 쓰는 추론 정도
        service = newService.apply("");                                // 빈칸 = 설정값(여기선 안 보냄)
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void 잘_맞는_책과_비슷한_책으로_나눠_저장해서_돌려준다() {
        AiBookSearchResponse res = service.search(ME,
                new AiBookSearchRequest("PLOT", "주인공이 감정을 잘 못 느끼는 소년인데 친구를 만나면서 바뀌는 이야기"));

        assertThat(res.mode()).isEqualTo("PLOT");
        assertThat(res.matches()).extracting(AiBookSearchResponse.Item::title).containsExactly("아몬드");
        assertThat(res.matches().getFirst().isbn13()).isEqualTo("9788936434267");
        assertThat(res.matches().getFirst().reason()).isEqualTo("감정을 못 느끼는 소년이 친구를 만나며 변해요.");
        assertThat(res.similar()).extracting(AiBookSearchResponse.Item::title).containsExactly("완득이");
        assertThat(receivedBody.get()).contains("\"book_search\"", "줄거리", "친구를 만나면서 바뀌는 이야기");
    }

    @Test
    void 구절은_구절용_프롬프트_AI가_0권이면_빈_목록_200() {
        aiAnswer.set("{\"books\":[]}");
        AiBookSearchResponse res = service.search(ME, new AiBookSearchRequest("QUOTE", "아무도 모르는 지어낸 문장"));

        assertThat(res.mode()).isEqualTo("QUOTE");
        assertThat(res.matches()).isEmpty();
        assertThat(res.similar()).isEmpty();
        assertThat(receivedBody.get()).contains("구절");
    }

    /* [BUG-13] AI가 related=false로 답하면 책을 같이 줬어도 버리고 빈 목록 (카카오도 안 불러요) */
    @Test
    void 책과_관계없는_글이라고_답하면_책을_줬어도_빈_목록() {
        aiAnswer.set("""
                {"related":false,"books":[
                  {"title":"아몬드","author":"손원평","kind":"MATCH","reason":"이유"}]}
                """);
        AiBookSearchResponse res = service.search(ME, new AiBookSearchRequest("PLOT", "내일 주식 오를까"));

        assertThat(res.matches()).isEmpty();
        assertThat(res.similar()).isEmpty();
        org.mockito.Mockito.verify(bookRepository, org.mockito.Mockito.never()).save(any(Book.class));
        assertThat(receivedBody.get()).contains("related");               // JSON 모양에 새 칸이 실려 감
    }

    /* [BUG-13] related=true면 예전과 똑같이 */
    @Test
    void 책을_찾는_글이라고_답하면_예전처럼_나눠서_돌려준다() {
        aiAnswer.set(AI_ANSWER.replace("{\"books\"", "{\"related\":true,\"books\""));
        AiBookSearchResponse res = service.search(ME, new AiBookSearchRequest("PLOT", "주식 공부를 처음 시작하고 싶어"));

        assertThat(res.matches()).extracting(AiBookSearchResponse.Item::title).containsExactly("아몬드");
        assertThat(res.similar()).extracting(AiBookSearchResponse.Item::title).containsExactly("완득이");
    }

    @Test
    void 책찾기_추론_정도를_설정하면_OpenAI_요청에_실려_간다_빈칸이면_안_보냄() {
        service.search(ME, new AiBookSearchRequest("QUOTE", "부끄러움 많은 생애를 보냈습니다"));
        assertThat(receivedBody.get()).doesNotContain("reasoning_effort");

        newService.apply("medium").search(ME, new AiBookSearchRequest("QUOTE", "부끄러움 많은 생애를 보냈습니다"));
        assertThat(receivedBody.get()).contains("\"reasoning_effort\":\"medium\"");
    }

    @Test
    void 비로그인이면_401_틀린_mode면_400_둘_다_AI를_안_부른다() {
        assertError(() -> service.search(null, new AiBookSearchRequest("PLOT", "소설")), ErrorCode.LOGIN_REQUIRED);
        assertError(() -> service.search(ME, new AiBookSearchRequest("MOOD", "소설")), ErrorCode.INVALID_INPUT);
        assertThat(aiCalls.get()).isZero();
    }

    @Test
    void OpenAI가_오류면_503_AI_FAILED() {
        aiStatus = 500;
        assertError(() -> service.search(ME, new AiBookSearchRequest("PLOT", "소설")), ErrorCode.AI_FAILED);
    }

    private static void assertError(Runnable call, ErrorCode code) {
        assertThatThrownBy(call::run).isInstanceOfSatisfying(BusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }

    private static String doc(String title, String author, String isbn) {
        return "{\"documents\":[{\"title\":\"" + title + "\",\"authors\":[\"" + author + "\"],\"publisher\":\"출판사\","
                + "\"thumbnail\":\"\",\"contents\":\"\",\"isbn\":\"" + isbn + "\"}]}";
    }

    private static void send(com.sun.net.httpserver.HttpExchange exchange, int status, String body)
            throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }
}
