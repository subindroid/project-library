package com.mercury.backend.ai.service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.mercury.backend.ai.dto.AiBookSearchPick;
import com.mercury.backend.ai.dto.AiBookSearchRequest;
import com.mercury.backend.ai.dto.AiBookSearchResponse;
import com.mercury.backend.ai.dto.AiBookSearchResponse.Item;
import com.mercury.backend.ai.service.BookMatcher.Verdict;
import com.mercury.backend.book.domain.Book;
import com.mercury.backend.book.service.BookDetailService;
import com.mercury.backend.external.openai.ChatOptions;
import com.mercury.backend.external.openai.OpenAiChatResult;
import com.mercury.backend.external.openai.OpenAiClient;
import com.mercury.backend.external.openai.OpenAiException;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.usage.domain.ApiName;
import com.mercury.backend.usage.service.ApiUsageService;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/*
 * [7.3] API-AI-04 AI 책찾기 (REQ-AI-07, API 목록 v2 2-7). 회원만
 * 흐름: 로그인 → mode·text 검사(400) → OpenAI 8권 (줄거리 32초·구절 22초까지) → 카카오 확인(8초, 7.1 BookMatcher)
 *      → 잘 맞는 책 3 + 비슷한 책 2 → 고른 책 book에 저장 → 응답
 * OpenAI 실패·시간 초과 → 503 AI_FAILED (AI-02와 같은 실패 화면)
 * AI가 0권 / 카카오 통과 0권 → 200 빈 목록 → 화면 "찾지 못했어요" (AI-07 ⑤. 실패가 아니라 "없음")
 * @Transactional 없음: AI를 기다리는 동안 DB 연결을 잡고 있지 않으려고 (7.1과 같음)
 * [12/2 멘토링 8] 책찾기만 추론 정도를 따로 (external.openai.book-search-reasoning-effort, 빈칸 = 전체 설정값)
 *   + AI가 준 책마다 카카오 확인 결과를 로그로 (왜 "찾지 못했어요"가 나왔는지 보려고. 사용자 글은 여전히 안 찍어요)
 * @RequiredArgsConstructor 대신 생성자를 직접 쓴 까닭: @Value를 생성자 칸에 붙이려고 (AiSearchService와 같음)
 */
@Slf4j
@Service
public class AiBookSearchService {

    private static final String SCHEMA_NAME = "book_search";

    private final OpenAiClient openAiClient;
    private final BookMatcher bookMatcher;
    private final BookDetailService bookDetailService;
    private final ApiUsageService apiUsageService;
    private final JsonMapper jsonMapper;
    private final String reasoningEffort;           // null = OpenAiClient 설정값 그대로

    public AiBookSearchService(OpenAiClient openAiClient, BookMatcher bookMatcher,
            BookDetailService bookDetailService, ApiUsageService apiUsageService, JsonMapper jsonMapper,
            @Value("${external.openai.book-search-reasoning-effort:}") String reasoningEffort) {
        this.openAiClient = openAiClient;
        this.bookMatcher = bookMatcher;
        this.bookDetailService = bookDetailService;
        this.apiUsageService = apiUsageService;
        this.jsonMapper = jsonMapper;
        this.reasoningEffort = reasoningEffort == null || reasoningEffort.isBlank() ? null : reasoningEffort.strip();
    }

    public AiBookSearchResponse search(Long memberId, AiBookSearchRequest request) {
        long start = System.nanoTime();
        if (memberId == null) {
            throw new BusinessException(ErrorCode.LOGIN_REQUIRED);                // AI-07 ⑧ 회원만
        }
        // 1) 값 검사 (OpenAI 전에. 틀리면 400, 돈 안 나감)
        BookSearchMode mode = BookSearchRule.mode(request == null ? null : request.mode());
        String text = BookSearchRule.checkText(request.text());

        // 2) OpenAI
        List<AiBookSearchPick> picks = askAi(mode, text);

        // 3) 카카오 확인 (picks와 같은 순서로 돌아와요) → 3 + 2
        List<Verdict> verdicts = bookMatcher.match(picks.stream().map(AiBookSearchPick::toBookPick).toList());
        logVerdicts(mode, picks, verdicts);
        BookSearchRule.Split split = BookSearchRule.split(picks, verdicts);

        // 4) 고른 책 저장 ([책 자세히]·[소장 도서관 보기]가 바로 되게, 7.1과 같음) → 응답 줄
        List<Item> matches = save(split.matches());
        List<Item> similar = save(split.similar());

        long passed = verdicts.stream().filter(Verdict::passed).count();
        log.info("AI 책찾기 {}: {}ms, AI {}권 → 카카오 통과 {} → 잘 맞는 {} + 비슷한 {}", mode,
                (System.nanoTime() - start) / 1_000_000, picks.size(), passed, matches.size(), similar.size());
        return new AiBookSearchResponse(mode.name(), matches, similar);
    }

    /* OpenAI에 묻고 답 읽기. 실패는 503, 0권은 빈 목록 (책과 관계없는 글이면 related=false → 빈 목록, 프롬프트 9번) */
    private List<AiBookSearchPick> askAi(BookSearchMode mode, String text) {
        ChatOptions options = new ChatOptions(Duration.ofSeconds(mode.aiSeconds()), reasoningEffort);
        apiUsageService.tryUse(ApiName.AI);                 // 세기만 (한도 없음, [11/12])
        try {
            OpenAiChatResult result = openAiClient.chatJson(BookSearchPrompt.system(mode), BookSearchPrompt.user(text),
                    SCHEMA_NAME, BookSearchPrompt.schema(), options);
            log.info("AI 책찾기 OpenAI: {}ms, 토큰 입력 {} 출력 {}", result.elapsedMillis(), result.promptTokens(),
                    result.completionTokens());
            AiBookSearchPick.Answer answer = jsonMapper.readValue(result.content(), AiBookSearchPick.Answer.class);
            if (answer.unrelated()) {
                // [BUG-13] AI가 "책을 찾는 글이 아님"이라고 답함 → 책을 줬어도 버리고 빈 목록 → 화면 "찾지 못했어요"
                log.info("AI 책찾기 {}: 책과 관계없는 글로 판단 → 빈 목록 (AI가 준 {}권 버림)", mode,
                        answer.books() == null ? 0 : answer.books().size());
                return List.of();
            }
            return answer.books() == null ? List.of() : answer.books().stream()
                    .filter(p -> p != null && p.title() != null && !p.title().isBlank())
                    .limit(BookSearchPrompt.ASK_COUNT)
                    .toList();
        } catch (OpenAiException | JacksonException e) {
            log.warn("AI 책찾기 실패: {}", e.getMessage());     // 사용자 글은 안 찍어요
            throw new BusinessException(ErrorCode.AI_FAILED);
        }
    }

    /*
     * [12/2] AI가 준 책 한 권마다 한 줄: "AI 책찾기 QUOTE 후보 1/8 MATCH 인간 실격 / 다자이 오사무 → 통과"
     * 찍는 것 = AI가 고른 제목·저자·kind·카카오 결과뿐 (사용자가 쓴 글은 안 찍어요)
     */
    private static void logVerdicts(BookSearchMode mode, List<AiBookSearchPick> picks, List<Verdict> verdicts) {
        for (int i = 0; i < picks.size(); i++) {
            AiBookSearchPick p = picks.get(i);
            Verdict v = verdicts.get(i);
            log.info("AI 책찾기 {} 후보 {}/{} {} {} / {} → {}", mode, i + 1, picks.size(), p.kind(), p.title(),
                    p.author(), v.passed() ? "통과" : "버림(" + v.reason() + ")");
        }
    }

    /* 한 권 저장 실패는 그 책만 빼요 (전체를 503으로 만들지 않음, 7.1과 같음) */
    private List<Item> save(List<Verdict> verdicts) {
        List<Item> items = new ArrayList<>();
        for (Verdict v : verdicts) {
            try {
                Book book = bookDetailService.saveFromKakao(v.doc());
                items.add(Item.of(book, v.pick().reason()));
            } catch (RuntimeException e) {
                log.warn("AI 책찾기 책 저장 실패 ({}): {}", v.doc().isbn13(), e.getClass().getSimpleName());
            }
        }
        return items;
    }
}
