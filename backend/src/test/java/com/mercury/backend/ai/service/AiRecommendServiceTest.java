package com.mercury.backend.ai.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.io.OutputStream;
import java.lang.reflect.Constructor;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.mercury.backend.ai.dto.AiRecommendRequest;
import com.mercury.backend.ai.dto.AiRecommendResponse;
import com.mercury.backend.ai.dto.AiRecommendResponse.FilledBy;
import com.mercury.backend.book.domain.Book;
import com.mercury.backend.book.repository.BookPopularityRepository;
import com.mercury.backend.book.repository.BookRepository;
import com.mercury.backend.book.service.BookDetailService;
import com.mercury.backend.book.service.BookQueryService;
import com.mercury.backend.book.service.BookWriter;
import com.mercury.backend.book.service.PopularBookService;
import com.mercury.backend.external.kakao.KakaoBookClient;
import com.mercury.backend.external.openai.OpenAiClient;
import com.mercury.backend.genre.domain.Genre;
import com.mercury.backend.genre.domain.GenreKeyword;
import com.mercury.backend.genre.repository.GenreKeywordRepository;
import com.mercury.backend.genre.repository.GenreRepository;
import com.mercury.backend.genre.service.GenreService;
import com.mercury.backend.global.config.TimeConfig;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.readinglog.domain.ReadingLog;
import com.mercury.backend.readinglog.repository.ReadingLogRepository;
import com.mercury.backend.readinglog.service.ReadingLogQueryService;
import com.mercury.backend.usage.repository.ApiUsageDailyRepository;
import com.mercury.backend.usage.service.ApiUsageService;
import com.sun.net.httpserver.HttpServer;

import tools.jackson.databind.json.JsonMapper;

/*
 * [7.1] AI-02 전체 흐름 (가짜 OpenAI + 가짜 카카오 = 내 PC 안의 작은 서버 하나)
 * 가짜는 인터페이스(저장소)에만 mock, 서비스는 진짜로 만들어요 (수빈 PC Mockito 규칙)
 * AI가 3권: 아몬드(통과) / 불편한 편의점(통과지만 이미 읽음) / 없는책(카카오에 없음)
 *   → 화면 = 아몬드 1권 (인기 대출은 비어 있어서 못 채움)
 */
class AiRecommendServiceTest {

    private static final Long ME = 7L;
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 25, 10, 0);
    private static final String AI_ANSWER = """
            {"books":[
              {"title":"아몬드","author":"손원평","genre":"소설","reason":"따뜻한 성장 이야기예요."},
              {"title":"불편한 편의점","author":"김호연","genre":"소설","reason":"이유"},
              {"title":"없는책","author":"누구","genre":"소설","reason":"이유"}]}
            """;

    private HttpServer server;
    private final AtomicInteger aiCalls = new AtomicInteger();
    private volatile int aiStatus = 200;
    private final BookRepository bookRepository = mock(BookRepository.class);
    private AiRecommendService service;

    @BeforeEach
    void setUp() throws IOException {
        JsonMapper mapper = JsonMapper.builder().build();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            aiCalls.incrementAndGet();
            String body = aiStatus != 200 ? "{\"error\":{\"message\":\"server\"}}"
                    : mapper.writeValueAsString(java.util.Map.of(
                            "choices", List.of(java.util.Map.of("finish_reason", "stop",
                                    "message", java.util.Map.of("content", AI_ANSWER))),
                            "usage", java.util.Map.of("prompt_tokens", 100, "completion_tokens", 200)));
            send(exchange, aiStatus, body);
        });
        server.createContext("/v3/search/book", exchange -> {
            String q = URLDecoder.decode(exchange.getRequestURI().getRawQuery(), StandardCharsets.UTF_8);
            String body = "{\"documents\":[]}";
            if (q.contains("query=아몬드")) {
                body = doc("아몬드", "손원평", "8936434268 9788936434267");
            } else if (q.contains("query=불편한 편의점")) {
                body = doc("불편한 편의점", "김호연", "9791161571188");
            }
            send(exchange, 200, body);
        });
        server.start();
        String base = "http://127.0.0.1:" + server.getAddress().getPort();

        // 장르: 1 소설(칩 성장), 2 과학(칩 우주)
        GenreRepository genreRepository = mock(GenreRepository.class);
        GenreKeywordRepository keywordRepository = mock(GenreKeywordRepository.class);
        List<Genre> genres = List.of(genre(1, "소설"), genre(2, "과학"));
        List<GenreKeyword> chips = List.of(chip(1, "성장"), chip(2, "우주"));
        when(genreRepository.findAllByOrderBySortOrderAscIdAsc()).thenReturn(genres);
        when(genreRepository.findAllById(any())).thenAnswer(inv -> {
            Collection<?> ids = inv.getArgument(0);
            return genres.stream().filter(g -> ids.contains(g.getId())).toList();
        });
        when(keywordRepository.findByGenreIdInOrderBySortOrderAscIdAsc(anyCollection())).thenAnswer(inv -> {
            Collection<?> ids = inv.getArgument(0);
            return chips.stream().filter(k -> ids.contains(k.getGenreId())).toList();
        });

        // 독서 기록: 불편한 편의점 (별점 5)
        ReadingLogRepository readingLogRepository = mock(ReadingLogRepository.class);
        when(readingLogRepository.findAllByMemberIdOrderByCreatedAtDescIdDesc(ME)).thenReturn(List.of(
                ReadingLog.create(null, "9791161571188", 5, "좋았어요", NOW)));
        Book read = Book.fromKakao("9791161571188", "불편한 편의점", "김호연", "나무옆의자", null, null, null, null,
                null, NOW);
        when(bookRepository.findAllById(any())).thenReturn(List.of(read));
        when(bookRepository.findById(any())).thenReturn(Optional.empty());
        when(bookRepository.save(any(Book.class))).thenAnswer(inv -> inv.getArgument(0));

        Clock clock = Clock.fixed(Instant.parse("2026-11-25T01:00:00Z"), TimeConfig.SEOUL);
        ApiUsageService usage = new ApiUsageService(mock(ApiUsageDailyRepository.class), clock, 400, 100, 500, 2500, 30000, 450);
        KakaoBookClient kakao = new KakaoBookClient(mapper, usage, "test-key", base);   // [7.4] 카카오도 몫을 세요
        service = new AiRecommendService(
                new GenreService(genreRepository, keywordRepository),
                new ReadingLogQueryService(readingLogRepository, new BookQueryService(bookRepository)),
                new OpenAiClient(mapper, "test-key", "test-model", 5, "", base),
                new BookMatcher(kakao),
                new BookDetailService(bookRepository, null, new BookWriter(bookRepository, null), kakao, null,
                        null, clock),
                new PopularBookService(mock(BookPopularityRepository.class), bookRepository),  // 인기 비어 있음
                usage,
                mapper, clock);
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void 통과한_책만_읽은_책은_빼고_저장해서_돌려준다() {
        AiRecommendResponse res = service.recommend(ME, request("FEMALE", "TWENTIES"));

        assertThat(res.books()).hasSize(1);
        AiRecommendResponse.Item item = res.books().getFirst();
        assertThat(item.isbn13()).isEqualTo("9788936434267");
        assertThat(item.title()).isEqualTo("아몬드");
        assertThat(item.reason()).isEqualTo("따뜻한 성장 이야기예요.");
        assertThat(item.filledBy()).isEqualTo(FilledBy.AI);
        assertThat(res.generatedAt().toString()).isEqualTo("2026-11-25T10:00+09:00");
        assertThat(aiCalls.get()).isEqualTo(1);
    }

    @Test
    void 비로그인이면_401_AI를_안_부른다() {
        assertError(() -> service.recommend(null, request("FEMALE", "TWENTIES")), ErrorCode.LOGIN_REQUIRED);
        assertThat(aiCalls.get()).isZero();
    }

    @Test
    void 성별이_틀리면_400_AI를_안_부른다() {
        assertError(() -> service.recommend(ME, request("ALL", "TWENTIES")), ErrorCode.INVALID_INPUT);
        assertThat(aiCalls.get()).isZero();
    }

    @Test
    void OpenAI가_오류면_503_AI_FAILED() {
        aiStatus = 500;
        assertError(() -> service.recommend(ME, request("NONE", "NONE")), ErrorCode.AI_FAILED);
    }

    private static AiRecommendRequest request(String gender, String ageGroup) {
        return new AiRecommendRequest(List.of(1, 2), List.of("성장", "우주"), gender, ageGroup);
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

    private static Genre genre(int id, String name) {
        Genre g = newInstance(Genre.class);
        ReflectionTestUtils.setField(g, "id", id);
        ReflectionTestUtils.setField(g, "name", name);
        ReflectionTestUtils.setField(g, "sortOrder", id);
        return g;
    }

    private static GenreKeyword chip(int genreId, String keyword) {
        GenreKeyword k = newInstance(GenreKeyword.class);
        ReflectionTestUtils.setField(k, "genreId", genreId);
        ReflectionTestUtils.setField(k, "keyword", keyword);
        ReflectionTestUtils.setField(k, "sortOrder", 1);
        return k;
    }

    private static <T> T newInstance(Class<T> type) {
        try {
            Constructor<T> c = type.getDeclaredConstructor();
            c.setAccessible(true);
            return c.newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
