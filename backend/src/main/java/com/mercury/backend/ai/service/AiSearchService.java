package com.mercury.backend.ai.service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.mercury.backend.ai.dto.AiSearchAnswer;
import com.mercury.backend.ai.dto.AiSearchRequest;
import com.mercury.backend.ai.dto.AiSearchResponse;
import com.mercury.backend.ai.dto.AiSearchResponse.AiConditions;
import com.mercury.backend.external.openai.ChatOptions;
import com.mercury.backend.external.openai.OpenAiChatResult;
import com.mercury.backend.external.openai.OpenAiClient;
import com.mercury.backend.external.openai.OpenAiException;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.library.dto.DistrictResponse;
import com.mercury.backend.library.service.DistrictService;
import com.mercury.backend.usage.domain.ApiName;
import com.mercury.backend.usage.service.ApiUsageService;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/*
 * [7.2] API-AI-01 말로 검색 (REQ-AI-01·02, API 목록 v2 2-7)
 * 흐름: 문장 검사(400) → 구 25개 → OpenAI (30초까지) → 답 검사 → { conditions, summary }
 *       OpenAI 실패·30초 넘음·키 없음·허용값 밖 → 503 AI_FAILED (화면은 실패 화면: 다시 시도 / 필터로 직접 찾기)
 * 시간: 목표 20초(화면 기다림 안내), 30초 넘으면 실패 (11/27 수빈 결정. 처음 요구사항은 3초)
 * [11/27 결정] 실패하면 키워드 검색으로 넘기던 것은 뺐어요. 30초 기다린 뒤 키워드 검색은 대부분 0곳이라
 *   오히려 헷갈려서 → AI 책찾기(7.3)·AI 추천(7.1)과 같은 503 AI_FAILED 하나로
 * 누구나 (비회원도). 검색 자체는 화면이 conditions로 LIB-01을 불러서 해요 (서버는 조건만)
 *
 * @RequiredArgsConstructor 대신 생성자를 직접 쓴 까닭: @Value(설정값)를 생성자 칸에 붙이려고
 *   (롬복이 만든 생성자에는 @Value가 안 옮겨 붙어요. lombok.config가 없어서)
 */
@Slf4j
@Service
public class AiSearchService {

    private static final String SCHEMA_NAME = "search_conditions";

    private final OpenAiClient openAiClient;
    private final DistrictService districtService;
    private final ApiUsageService apiUsageService;
    private final JsonMapper jsonMapper;
    private final Clock clock;
    private final ChatOptions chatOptions;          // 30초 + 추론 정도 (application.properties)

    public AiSearchService(OpenAiClient openAiClient, DistrictService districtService,
            ApiUsageService apiUsageService, JsonMapper jsonMapper, Clock clock,
            @Value("${external.openai.search-timeout-seconds:30}") int timeoutSeconds,
            @Value("${external.openai.search-reasoning-effort:}") String reasoningEffort) {
        this.openAiClient = openAiClient;
        this.districtService = districtService;
        this.apiUsageService = apiUsageService;
        this.jsonMapper = jsonMapper;
        this.clock = clock;
        String effort = reasoningEffort == null || reasoningEffort.isBlank() ? null : reasoningEffort.strip();
        this.chatOptions = new ChatOptions(Duration.ofSeconds(timeoutSeconds), effort);   // null = 기본 설정값
    }

    public AiSearchResponse search(AiSearchRequest request) {
        long start = System.nanoTime();
        // 1) 문장 검사 (외부 호출 전에. 틀리면 400)
        String sentence = SearchConditionRule.checkSentence(request == null ? null : request.sentence());

        // 2) 구 25개 (이름 ↔ 코드)
        List<DistrictResponse> districts = districtService.getDistricts();
        List<String> names = districts.stream().map(DistrictResponse::name).toList();
        Map<String, String> codeByName = districts.stream()
                .collect(Collectors.toMap(DistrictResponse::name, DistrictResponse::code));
        Map<String, String> nameByCode = districts.stream()
                .collect(Collectors.toMap(DistrictResponse::code, DistrictResponse::name));

        // 3) AI → 조건. 어떤 실패든 503
        try {
            AiSearchAnswer answer = askAi(sentence, names);
            AiConditions conditions = SearchConditionRule.toConditions(answer, codeByName);
            log.info("말로 검색: 성공, {}ms", elapsed(start));
            return new AiSearchResponse(conditions, SearchConditionRule.summary(conditions, nameByCode));
        } catch (OpenAiException | JacksonException | IllegalArgumentException e) {
            // 문장은 안 찍어요 (사용자가 쓴 글). 실패 까닭만
            log.warn("말로 검색: 실패 ({}), {}ms", e.getMessage(), elapsed(start));
            throw new BusinessException(ErrorCode.AI_FAILED);
        }
    }

    /* OpenAI 한 번 (30초까지). 답 JSON → AiSearchAnswer */
    private AiSearchAnswer askAi(String sentence, List<String> districtNames) {
        String system = SearchConditionPrompt.system(LocalDateTime.now(clock), districtNames);
        String user = SearchConditionPrompt.user(sentence);
        apiUsageService.tryUse(ApiName.AI);                 // 세기만 (한도 없음, [11/12])
        OpenAiChatResult result = openAiClient.chatJson(system, user, SCHEMA_NAME,
                SearchConditionPrompt.schema(districtNames), chatOptions);
        log.info("말로 검색 OpenAI: {}ms, 토큰 입력 {} 출력 {}", result.elapsedMillis(), result.promptTokens(),
                result.completionTokens());
        return jsonMapper.readValue(result.content(), AiSearchAnswer.class);
    }

    private static long elapsed(long start) {
        return (System.nanoTime() - start) / 1_000_000;
    }
}
