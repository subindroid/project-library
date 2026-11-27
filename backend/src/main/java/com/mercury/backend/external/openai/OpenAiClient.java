package com.mercury.backend.external.openai;

import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/*
 * [7.1] OpenAI 채팅 (POST https://api.openai.com/v1/chat/completions, 헤더 Authorization: Bearer 키)
 * AI 추천(7.1)·말로 검색(7.2)·AI 책찾기(7.3)가 같이 써요 (WBS 7.3 "7.1과 같은 OpenAI 호출부")
 *
 * "구조화된 출력"(response_format = json_schema, strict = true)을 써요
 *   → AI가 우리가 준 JSON 모양 그대로만 답해요 (NFR-07 ③ "AI 응답은 정해진 JSON 형식만")
 *   → 모양이 틀린 답을 고쳐 읽는 코드가 필요 없어요. 그래도 읽다가 실패하면 부른 쪽이 AI_FAILED로
 *
 * 설정 (application.properties ← .env)
 *   external.openai.api-key          OPENAI_API_KEY (Moderation과 같은 키, 11/6 결정)
 *   external.openai.model            OPENAI_MODEL, 기본 gpt-6-luna (10/29·11/2 테스트 모델)
 *   external.openai.timeout-seconds  OPENAI_TIMEOUT_SECONDS, 기본 50 (화면이 60초에 실패 화면이라, 카카오 확인 몫을 남김)
 *   external.openai.reasoning-effort OPENAI_REASONING_EFFORT, 기본 빈칸 = 안 보냄 (승은 시험용, 모델이 받는지는 [추정])
 *
 * [7.2] 부르는 쪽마다 기다리는 시간·추론 정도가 달라서 chatJson(…, ChatOptions)를 더했어요
 *   말로 검색 = 30초(AI-01, 11/27), AI 책찾기 = 22·32초(AI-07), AI 추천 = 위 설정값 그대로(옛 chatJson)
 */
@Slf4j
@Component
public class OpenAiClient {

    private static final String DEFAULT_BASE_URL = "https://api.openai.com";

    private final RestClient restClient;
    private final Duration defaultTimeout;      // [7.2] 설정값 (ChatOptions에 시간이 없을 때)
    private final JsonMapper jsonMapper;
    private final String apiKey;
    private final String model;
    private final String reasoningEffort;

    public OpenAiClient(JsonMapper jsonMapper,
            @Value("${external.openai.api-key:}") String apiKey,
            @Value("${external.openai.model:gpt-6-luna}") String model,
            @Value("${external.openai.timeout-seconds:50}") int timeoutSeconds,
            @Value("${external.openai.reasoning-effort:}") String reasoningEffort,
            @Value("${external.openai.base-url:" + DEFAULT_BASE_URL + "}") String baseUrl) {
        this.defaultTimeout = Duration.ofSeconds(timeoutSeconds);
        this.restClient = RestClient.builder().baseUrl(baseUrl).requestFactory(factory(defaultTimeout)).build();
        this.jsonMapper = jsonMapper;
        this.apiKey = apiKey;
        this.model = model;
        this.reasoningEffort = reasoningEffort;
    }

    public boolean hasKey() {
        return apiKey != null && !apiKey.isBlank();
    }

    public String model() {
        return model;
    }

    /*
     * 채팅 한 번: system(규칙) + user(이번 요청) → 우리가 준 JSON 모양(schema)으로 답 받기
     * schemaName: 영어·숫자·밑줄만 (OpenAI 규칙). 예) "book_recommendation"
     * 실패하면 OpenAiException (시간 초과·HTTP 오류·거절·잘림·키 없음)
     */
    public OpenAiChatResult chatJson(String system, String user, String schemaName, Map<String, Object> schema) {
        return chatJson(system, user, schemaName, schema, ChatOptions.DEFAULT);       // [7.1] 설정값 그대로
    }

    /*
     * [7.2] 같은 일 + 이번 호출만 다른 시간·추론 정도 (ChatOptions의 칸이 null이면 설정값)
     * 예) 말로 검색: chatJson(system, user, "search_conditions", schema, new ChatOptions(Duration.ofSeconds(30), null))
     */
    public OpenAiChatResult chatJson(String system, String user, String schemaName, Map<String, Object> schema,
            ChatOptions options) {
        if (!hasKey()) {
            throw new OpenAiException("OpenAI 키(external.openai.api-key ← .env의 OPENAI_API_KEY)가 비어 있어요.");
        }
        String effort = options.reasoningEffort() != null ? options.reasoningEffort() : reasoningEffort;
        String requestBody = jsonMapper.writeValueAsString(requestBody(system, user, schemaName, schema, effort));
        // 시간이 설정값과 다르면 이번 호출만 쓰는 RestClient (mutate = 주소·설정은 그대로 복사하고 기다리는 시간만 바꿈)
        RestClient client = options.timeout() == null || options.timeout().equals(defaultTimeout)
                ? restClient
                : restClient.mutate().requestFactory(factory(options.timeout())).build();
        long start = System.nanoTime();
        String body;
        try {
            byte[] bytes = client.post()
                    .uri("/v1/chat/completions")
                    .header("Authorization", "Bearer " + apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(requestBody.getBytes(StandardCharsets.UTF_8))
                    .retrieve()
                    .body(byte[].class);
            body = bytes == null ? "" : new String(bytes, StandardCharsets.UTF_8);
        } catch (RestClientResponseException e) {
            // 401 키 틀림, 429 분당 한도·잔액 없음, 5xx OpenAI 쪽 문제. 본문 앞부분만 (키는 본문에 안 들어 있음)
            String head = e.getResponseBodyAsString();
            throw new OpenAiException("HTTP " + e.getStatusCode().value() + " "
                    + head.substring(0, Math.min(200, head.length())));
        } catch (RestClientException e) {
            // 시간 초과는 연결 중(ResourceAccessException)이나 답을 읽는 중(원인이 SocketTimeoutException) 둘 다 와요
            if (e instanceof ResourceAccessException || causedBy(e, SocketTimeoutException.class)) {
                throw new OpenAiException("시간 초과 또는 연결 실패 (" + e.getClass().getSimpleName() + ")");
            }
            throw new OpenAiException("호출 실패 (" + e.getClass().getSimpleName() + ")");
        }
        long elapsed = (System.nanoTime() - start) / 1_000_000;
        return parse(body, elapsed);
    }

    /* 연결 5초 + 답을 기다리는 최대 시간 (답이 한 번에 와서 사실상 "AI가 다 쓸 때까지" 시간) */
    private static SimpleClientHttpRequestFactory factory(Duration readTimeout) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(readTimeout);
        return factory;
    }

    /* 보낼 JSON (Map → 글자). 순서를 지키려고 LinkedHashMap (로그로 볼 때 읽기 쉽게) */
    Map<String, Object> requestBody(String system, String user, String schemaName, Map<String, Object> schema,
            String reasoningEffort) {
        Map<String, Object> jsonSchema = new LinkedHashMap<>();
        jsonSchema.put("name", schemaName);
        jsonSchema.put("strict", true);                 // 모양을 꼭 지키게
        jsonSchema.put("schema", schema);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("messages", List.of(
                Map.of("role", "system", "content", system),
                Map.of("role", "user", "content", user)));
        body.put("response_format", Map.of("type", "json_schema", "json_schema", jsonSchema));
        if (reasoningEffort != null && !reasoningEffort.isBlank()) {
            body.put("reasoning_effort", reasoningEffort.strip());     // low / medium / high (모델이 받는 경우만)
        }
        return body;
    }

    /* 응답 글자 → 결과. 거절(refusal)·잘림(finish_reason = length)·빈 답은 실패 */
    OpenAiChatResult parse(String body, long elapsedMillis) {
        ChatResponse res;
        try {
            res = jsonMapper.readValue(body, ChatResponse.class);
        } catch (JacksonException e) {
            throw new OpenAiException("응답을 못 읽음");
        }
        if (res.choices() == null || res.choices().isEmpty() || res.choices().getFirst().message() == null) {
            throw new OpenAiException("답이 비어 있음");
        }
        Choice choice = res.choices().getFirst();
        if (choice.message().refusal() != null) {
            throw new OpenAiException("AI가 답을 거절함: " + choice.message().refusal());
        }
        if ("length".equals(choice.finishReason())) {
            throw new OpenAiException("답이 길이 제한에서 잘림");     // 잘린 JSON은 못 읽어요
        }
        String content = choice.message().content();
        if (content == null || content.isBlank()) {
            throw new OpenAiException("답이 비어 있음");
        }
        int in = res.usage() == null ? 0 : res.usage().promptTokens();
        int out = res.usage() == null ? 0 : res.usage().completionTokens();
        return new OpenAiChatResult(content, in, out, elapsedMillis);
    }

    /* 예외의 원인을 따라 올라가며 이 종류가 있나 (e.getCause()의 getCause()...) */
    static boolean causedBy(Throwable e, Class<? extends Throwable> type) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (type.isInstance(t)) {
                return true;
            }
        }
        return false;
    }

    // ---- OpenAI 응답 모양 (필요한 칸만. 나머지 칸은 무시) ----

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ChatResponse(@JsonProperty("choices") List<Choice> choices, @JsonProperty("usage") Usage usage) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Choice(@JsonProperty("message") Message message, @JsonProperty("finish_reason") String finishReason) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Message(@JsonProperty("content") String content, @JsonProperty("refusal") String refusal) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Usage(@JsonProperty("prompt_tokens") int promptTokens,
            @JsonProperty("completion_tokens") int completionTokens) {
    }
}
