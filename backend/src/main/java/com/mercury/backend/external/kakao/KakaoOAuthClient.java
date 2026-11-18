package com.mercury.backend.external.kakao;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriComponentsBuilder;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;

import lombok.extern.slf4j.Slf4j;

/*
 * 카카오 로그인 진짜 구현 (카카오 개발자 문서 REST API, 11/18 확인)
 *  1. 인가 코드 받기  GET  <https://kauth.kakao.com/oauth/authorize>  (브라우저가 감)
 *  2. 토큰 받기       POST <https://kauth.kakao.com/oauth/token>      (서버가 부름, form 형식)
 *  3. 사용자 정보     GET  <https://kapi.kakao.com/v2/user/me>        (서버가 부름, Bearer 토큰)
 *
 * 설정 (application.properties, 값은 .env)
 *  external.kakao.rest-api-key   = REST API 키 = client_id (책 검색과 같은 키)
 *  external.kakao.client-secret  = 클라이언트 시크릿 (카카오는 처음부터 켜져 있음. 껐으면 비워 둠)
 *  external.kakao.redirect-uri   = 카카오 콘솔에 등록한 콜백 주소와 한 글자도 다르면 안 됨 (KOE006)
 *  external.kakao.auth-base-url / api-base-url = 보통 그대로. 테스트 때만 가짜 서버 주소로 바꿈
 */
@Slf4j
@Component
public class KakaoOAuthClient implements KakaoLoginClient {

    private final String restApiKey;
    private final String clientSecret;
    private final String redirectUri;
    private final String authBaseUrl;
    private final RestClient restClient;

    public KakaoOAuthClient(
            @Value("${external.kakao.rest-api-key:}") String restApiKey,
            @Value("${external.kakao.client-secret:}") String clientSecret,
            @Value("${external.kakao.redirect-uri}") String redirectUri,
            @Value("${external.kakao.auth-base-url:<https://kauth.kakao.com>}") String authBaseUrl,
            @Value("${external.kakao.api-base-url:<https://kapi.kakao.com>}") String apiBaseUrl) {
        this.restApiKey = restApiKey;
        this.clientSecret = clientSecret;
        this.redirectUri = redirectUri;
        this.authBaseUrl = authBaseUrl;

        // 5초 안에 연결·응답이 없으면 실패 (안 정하면 무한정 기다릴 수 있음)
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.restClient = RestClient.builder().requestFactory(factory).baseUrl(apiBaseUrl).build();
    }

    /* 1. 브라우저를 보낼 카카오 로그인 주소 */
    @Override
    public String authorizeUrl(String state) {
        return UriComponentsBuilder.fromUriString(authBaseUrl + "/oauth/authorize")
                .queryParam("response_type", "code")
                .queryParam("client_id", restApiKey)
                .queryParam("redirect_uri", redirectUri)
                .queryParam("state", state)
                .encode() // 주소에 못 쓰는 글자(: / 등)를 %3A 같은 모양으로
                .toUriString();
    }

    /* 2 + 3 */
    @Override
    public KakaoProfile fetchProfile(String code) {
        try {
            String accessToken = requestToken(code);
            KakaoUserResponse user = restClient.get()
                    .uri("/v2/user/me?secure_resource=true") // true = 사진 주소를 https로 (우리 사이트가 https라서)
                    .header("Authorization", "Bearer " + accessToken)
                    .retrieve() // 4xx·5xx면 RestClientException
                    .body(KakaoUserResponse.class);
            if (user == null || user.id() == null) {
                throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR);
            }
            return user.toProfile();
        } catch (RestClientException e) {
            // 키가 틀렸거나(KOE...), 코드가 만료됐거나, 카카오 서버 문제. 토큰·키는 로그에 안 남김
            log.warn("카카오 로그인 실패: {}", e.getMessage());
            throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR);
        }
    }

    private String requestToken(String code) {
        // 토큰 받기는 JSON이 아니라 form 형식 (Content-Type: application/x-www-form-urlencoded)
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "authorization_code");
        form.add("client_id", restApiKey);
        form.add("redirect_uri", redirectUri); // ①에서 쓴 주소와 똑같아야 함
        form.add("code", code);
        if (!clientSecret.isBlank()) {
            form.add("client_secret", clientSecret);
        }

        KakaoTokenResponse token = restClient.post()
                .uri(authBaseUrl + "/oauth/token") // 전체 주소를 주면 baseUrl(kapi) 대신 이 주소로
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(KakaoTokenResponse.class);
        if (token == null || token.accessToken() == null) {
            throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR);
        }
        return token.accessToken();
    }
}