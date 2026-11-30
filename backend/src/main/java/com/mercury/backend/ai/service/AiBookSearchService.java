package com.mercury.backend.ai.service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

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

import lombok.RequiredArgsConstructor;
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
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiBookSearchService {

    private static final String SCHEMA_NAME = "book_search";

    private final OpenAiClient openAiClient;
    private final BookMatcher bookMatcher;
    private final BookDetailService bookDetailService;
    private final ApiUsageService apiUsageService;
    private final JsonMapper jsonMapper;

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
        BookSearchRule.Split split = BookSearchRule.split(picks, verdicts);

        // 4) 고른 책 저장 ([책 자세히]·[소장 도서관 보기]가 바로 되게, 7.1과 같음) → 응답 줄
        List<Item> matches = save(split.matches());
        List<Item> similar = save(split.similar());

        long passed = verdicts.stream().filter(Verdict::passed).count();
        log.info("AI 책찾기 {}: {}ms, AI {}권 → 카카오 통과 {} → 잘 맞는 {} + 비슷한 {}", mode,
                (System.nanoTime() - start) / 1_000_000, picks.size(), passed, matches.size(), similar.size());
        return new AiBookSearchResponse(mode.name(), matches, similar);
    }

    /* OpenAI에 묻고 답 읽기. 실패는 503, 0권은 빈 목록 (책과 관계없는 글이면 AI가 []를 줘요, 프롬프트 8번) */
    private List<AiBookSearchPick> askAi(BookSearchMode mode, String text) {
        ChatOptions options = new ChatOptions(Duration.ofSeconds(mode.aiSeconds()), null);
        apiUsageService.tryUse(ApiName.AI);                 // 세기만 (한도 없음, [11/12])
        try {
            OpenAiChatResult result = openAiClient.chatJson(BookSearchPrompt.system(mode), BookSearchPrompt.user(text),
                    SCHEMA_NAME, BookSearchPrompt.schema(), options);
            log.info("AI 책찾기 OpenAI: {}ms, 토큰 입력 {} 출력 {}", result.elapsedMillis(), result.promptTokens(),
                    result.completionTokens());
            AiBookSearchPick.Answer answer = jsonMapper.readValue(result.content(), AiBookSearchPick.Answer.class);
            return answer.books() == null ? List.of() : answer.books().stream()
                    .filter(p -> p != null && p.title() != null && !p.title().isBlank())
                    .limit(BookSearchPrompt.ASK_COUNT)
                    .toList();
        } catch (OpenAiException | JacksonException e) {
            log.warn("AI 책찾기 실패: {}", e.getMessage());     // 사용자 글은 안 찍어요
            throw new BusinessException(ErrorCode.AI_FAILED);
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
