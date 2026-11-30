package com.mercury.backend.external.openai;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.usage.domain.ApiName;
import com.mercury.backend.usage.service.ApiUsageService;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/*
 * [6.7] OpenAI Moderation (POST https://api.openai.com/v1/moderations, 모델 omni-moderation-latest)
 * 형식 근거: week6/OpenAI_Moderation_응답형식_1112.md + 실제 응답 docs/data-samples/openai/ (11/12 수빈 Postman)
 *
 * 보내는 모양: {"model":"omni-moderation-latest","input":[{"type":"image_url","image_url":{"url":"data:image/jpeg;base64,…"}}]}
 *   → 사진을 글자(base64)로 바꿔 보내요. 우리 서버 사진은 인터넷 주소가 없어서 OpenAI가 주소로는 못 열어요
 * 받는 것: results[0].flagged (true면 막기) + categories (걸린 종류, 로그용)
 *
 * 키는 AI 추천과 같은 external.openai.api-key (11/6 결정). 11/26 수빈이 키를 Moderation + gpt-6-luna만 쓰게 제한해 둠
 * 호출 수: api_usage_daily MODERATION +1 (세기만, 한도 없음 [11/12])
 */
@Slf4j
@Component
public class OpenAiModerationClient implements ModerationClient {

    static final String MODEL = "omni-moderation-latest";   // 사진 검사는 이 모델만 돼요
    private static final String DEFAULT_BASE_URL = "https://api.openai.com";

    private final RestClient restClient;
    private final JsonMapper jsonMapper;
    private final ApiUsageService apiUsageService;
    private final String apiKey;

    public OpenAiModerationClient(JsonMapper jsonMapper, ApiUsageService apiUsageService,
            @Value("${external.openai.api-key:}") String apiKey,
            @Value("${external.openai.moderation-timeout-seconds:15}") int timeoutSeconds,
            @Value("${external.openai.base-url:" + DEFAULT_BASE_URL + "}") String baseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(timeoutSeconds));   // 보통 1~2초 [추정], 15초 넘으면 실패로 [제안]
        this.restClient = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
        this.jsonMapper = jsonMapper;
        this.apiUsageService = apiUsageService;
        this.apiKey = apiKey;
    }

    @Override
    public ModerationResult checkImage(byte[] image, String mimeType) {
        if (apiKey == null || apiKey.isBlank()) {
            log.warn("Moderation 못 함: OpenAI 키(.env OPENAI_API_KEY)가 비어 있어요");
            throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR);
        }
        String dataUrl = "data:" + mimeType + ";base64," + Base64.getEncoder().encodeToString(image);
        Map<String, Object> body = Map.of(
                "model", MODEL,
                "input", List.of(Map.of("type", "image_url", "image_url", Map.of("url", dataUrl))));

        apiUsageService.tryUse(ApiName.MODERATION);   // 부르기 직전에 세기 (한도 없음 = 늘 true)
        String responseBody;
        try {
            byte[] bytes = restClient.post()
                    .uri("/v1/moderations")
                    .header("Authorization", "Bearer " + apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(jsonMapper.writeValueAsString(body).getBytes(StandardCharsets.UTF_8))
                    .retrieve()
                    .body(byte[].class);
            responseBody = bytes == null ? "" : new String(bytes, StandardCharsets.UTF_8);
        } catch (RestClientResponseException e) {
            // 403(키가 Moderation을 못 쓰게 막힘, docs/data-samples/openai/error_403_forbidden.json)·401·429·5xx
            // 로그에 키는 안 남겨요 (응답 본문에도 키는 없음). 사진 base64도 안 남김
            log.warn("Moderation 실패: HTTP {}", e.getStatusCode().value());
            throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR);
        } catch (RestClientException e) {
            log.warn("Moderation 실패: 시간 초과 또는 연결 실패 ({})", e.getClass().getSimpleName());
            throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR);
        }
        return parse(responseBody);
    }

    /* 응답 글자 → 결과. results가 비었거나 못 읽으면 검사 못 한 것으로 (502) */
    ModerationResult parse(String body) {
        ModerationResponse res;
        try {
            res = jsonMapper.readValue(body, ModerationResponse.class);
        } catch (JacksonException e) {
            log.warn("Moderation 응답을 못 읽음");
            throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR);
        }
        if (res.results() == null || res.results().isEmpty()) {
            log.warn("Moderation 응답에 results가 없음");
            throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR);
        }
        Result first = res.results().getFirst();
        // categories는 {"violence": true, "illicit": null, …} → true인 이름만 (null은 false로 봄, 응답형식 문서 3-2)
        List<String> flagged = first.categories() == null ? List.of()
                : first.categories().entrySet().stream()
                        .filter(e -> Boolean.TRUE.equals(e.getValue()))
                        .map(Map.Entry::getKey)
                        .sorted()
                        .toList();
        return new ModerationResult(first.flagged(), flagged);
    }

    // ---- OpenAI 응답 모양 (필요한 칸만) ----

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ModerationResponse(@JsonProperty("results") List<Result> results) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Result(@JsonProperty("flagged") boolean flagged,
            @JsonProperty("categories") Map<String, Boolean> categories) {
    }
}
