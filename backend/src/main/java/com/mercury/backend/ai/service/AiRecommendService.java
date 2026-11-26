package com.mercury.backend.ai.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

import org.springframework.stereotype.Service;

import com.mercury.backend.ai.dto.AiBookAnswer;
import com.mercury.backend.ai.dto.AiBookPick;
import com.mercury.backend.ai.dto.AiRecommendRequest;
import com.mercury.backend.ai.dto.AiRecommendResponse;
import com.mercury.backend.ai.dto.AiRecommendResponse.FilledBy;
import com.mercury.backend.ai.dto.AiRecommendResponse.Item;
import com.mercury.backend.ai.service.BookMatcher.Verdict;
import com.mercury.backend.book.domain.Book;
import com.mercury.backend.book.service.BookDetailService;
import com.mercury.backend.book.service.PopularBookService;
import com.mercury.backend.external.openai.OpenAiChatResult;
import com.mercury.backend.external.openai.OpenAiClient;
import com.mercury.backend.external.openai.OpenAiException;
import com.mercury.backend.genre.dto.GenreChoice;
import com.mercury.backend.genre.service.GenreService;
import com.mercury.backend.global.config.TimeConfig;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.readinglog.dto.ReadingHistoryItem;
import com.mercury.backend.readinglog.service.ReadingLogQueryService;
import com.mercury.backend.usage.domain.ApiName;
import com.mercury.backend.usage.service.ApiUsageService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/*
 * [7.1] API-AI-02 AI 추천 (AI-02·04·05, API 목록 v2)
 * 흐름: 로그인 → 값 검사 → 독서 기록 → OpenAI 8권 → 카카오 확인 → 읽은 책 빼고 장르 번갈아 5권
 *      → 통과 책 book에 저장 → 모자라면 인기 대출 랜덤 → 응답
 * @Transactional 없음: AI를 최대 50초 기다리는 동안 DB 연결을 잡고 있지 않으려고 (6.5 HoldingService와 같음)
 *   저장은 BookDetailService.saveFromKakao 안에서 한 권씩
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiRecommendService {

    private static final String SCHEMA_NAME = "book_recommendation";

    private final GenreService genreService;
    private final ReadingLogQueryService readingLogQueryService;
    private final OpenAiClient openAiClient;
    private final BookMatcher bookMatcher;
    private final BookDetailService bookDetailService;
    private final PopularBookService popularBookService;
    private final ApiUsageService apiUsageService;
    private final JsonMapper jsonMapper;
    private final Clock clock;

    public AiRecommendResponse recommend(Long memberId, AiRecommendRequest request) {
        long start = System.nanoTime();
        if (memberId == null) {
            throw new BusinessException(ErrorCode.LOGIN_REQUIRED);              // AI-02 = 회원
        }
        // 1) 값 검사 (외부 호출 전에. 틀리면 400, OpenAI 돈이 안 나감)
        String genderLabel = AiPickRule.genderLabel(request.gender());
        String ageLabel = AiPickRule.ageLabel(request.ageGroup());
        GenreChoice choice = genreService.checkChoice(request.genreIds(), request.keywords());

        // 2) 독서 기록 (최근부터 전체). 프롬프트에는 앞 20줄만, 빼기에는 전체
        List<ReadingHistoryItem> history = readingLogQueryService.historyForAi(memberId);
        Set<String> readIsbns = new HashSet<>();
        Set<String> readTitles = new HashSet<>();
        for (ReadingHistoryItem h : history) {
            readIsbns.add(h.isbn13());
            String t = BookMatchRule.normTitle(h.title());
            if (!t.isEmpty()) {
                readTitles.add(t);
            }
        }

        // 3) OpenAI
        List<AiBookPick> picks = askAi(choice, ageLabel, genderLabel, history);

        // 4) 카카오 확인 → 화면 5권 고르기
        List<Verdict> verdicts = bookMatcher.match(picks);
        List<Verdict> passed = verdicts.stream().filter(Verdict::passed).toList();
        List<Verdict> chosen = AiPickRule.chooseAi(passed, choice.chosenGenres(), readIsbns, readTitles);

        // 5) 고른 책 저장 (BOOK-03 [책 자세히]를 눌렀을 때 바로 열리게, AI-05 ⑩) → 응답 줄
        List<Item> items = new ArrayList<>();
        Set<String> usedIsbns = new HashSet<>(readIsbns);
        Set<String> usedTitles = new HashSet<>(readTitles);
        for (Verdict v : chosen) {
            try {
                Book book = bookDetailService.saveFromKakao(v.doc());
                items.add(Item.of(book, v.pick().reason(), FilledBy.AI));
                usedIsbns.add(book.getIsbn13());
                usedTitles.add(BookMatchRule.normTitle(book.getTitle()));
            } catch (RuntimeException e) {
                // 한 권 저장 실패로 전체를 503으로 만들지 않음 → 그 자리는 인기 책으로 채워짐
                log.warn("AI 추천 책 저장 실패 ({}): {}", v.doc().isbn13(), e.getClass().getSimpleName());
            }
        }

        // 6) 모자라면 인기 대출 ALL/ALL에서 랜덤
        int need = AiPickRule.SHOW_COUNT - items.size();
        List<Book> fill = need > 0
                ? AiPickRule.fillPopular(popularBookService.latestAllBooks(), usedIsbns, usedTitles, need,
                        ThreadLocalRandom.current())
                : List.of();
        for (Book b : fill) {
            items.add(Item.of(b, AiPickRule.POPULAR_REASON, FilledBy.POPULAR));
        }
        if (items.isEmpty()) {
            throw new BusinessException(ErrorCode.AI_FAILED);                  // 보여 줄 책이 한 권도 없음
        }

        // 7) 한 줄 기록 (개인 정보 없이: 숫자만). 승은이 시간·버림 비율을 볼 때 씀
        long dropped = verdicts.size() - passed.size();
        log.info("AI 추천: {}ms, AI {}권 → 카카오 통과 {} (버림 {}) → 화면 AI {} + 인기 {}",
                (System.nanoTime() - start) / 1_000_000, picks.size(), passed.size(), dropped,
                items.size() - fill.size(), fill.size());
        return new AiRecommendResponse(items,
                OffsetDateTime.now(clock.withZone(TimeConfig.SEOUL)).truncatedTo(ChronoUnit.SECONDS));  // 초까지 (예시 모양)
    }

    /* OpenAI에 묻고 답을 읽기. 어떤 실패든 503 AI_FAILED (API 목록 v2: 실패·시간 초과 → S10-3) */
    private List<AiBookPick> askAi(GenreChoice choice, String ageLabel, String genderLabel,
            List<ReadingHistoryItem> history) {
        String system = RecommendPrompt.system(choice.allGenres());
        String user = RecommendPrompt.user(choice, ageLabel, genderLabel, history);
        Map<String, Object> schema = RecommendPrompt.schema(choice.allGenres());
        apiUsageService.tryUse(ApiName.AI);                 // 세기만 (AI는 하루 한도 없음, [11/12])
        try {
            OpenAiChatResult result = openAiClient.chatJson(system, user, SCHEMA_NAME, schema);
            log.info("AI 추천 OpenAI: {}ms, 토큰 입력 {} 출력 {}", result.elapsedMillis(), result.promptTokens(),
                    result.completionTokens());
            AiBookAnswer answer = jsonMapper.readValue(result.content(), AiBookAnswer.class);
            List<AiBookPick> picks = answer.books() == null ? List.of() : answer.books().stream()
                    .filter(p -> p != null && p.title() != null && !p.title().isBlank())
                    .limit(RecommendPrompt.ASK_COUNT)
                    .toList();
            if (picks.isEmpty()) {
                throw new OpenAiException("책이 0권");
            }
            return picks;
        } catch (OpenAiException | JacksonException e) {
            log.warn("AI 추천 실패: {}", e.getMessage());   // OpenAiException 메시지에는 키가 없음 (4단계)
            throw new BusinessException(ErrorCode.AI_FAILED);
        }
    }
}
