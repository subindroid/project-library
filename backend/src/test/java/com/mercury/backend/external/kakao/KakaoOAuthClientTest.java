package com.mercury.backend.external.kakao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/*
 * KakaoOAuthClient를 "가짜 카카오 서버"에 붙여 보는 테스트
 * 가짜 서버 = 자바에 들어 있는 작은 HTTP 서버(HttpServer). 진짜 카카오·키 없이 돌아감
 * 응답 JSON은 카카오 문서 예시 모양에서 우리가 쓰는 칸만 남긴 것
 */
class KakaoOAuthClientTest {

    private HttpServer server;
    private String baseUrl;
    private final List<String> tokenRequestBodies = new ArrayList<>(); // 토큰 요청에 뭘 보냈는지 기록
    private final List<String> authHeaders = new ArrayList<>(); // 사용자 정보 요청의 Authorization 기록
    private String userJson;
    private int tokenStatus = 200;

    @BeforeEach
    void startFakeKakao() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0); // 0 = 빈 포트 아무거나
        server.createContext("/oauth/token", ex -> {
            tokenRequestBodies.add(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            reply(ex, tokenStatus, tokenStatus == 200
                    ? "{\"token_type\":\"bearer\",\"access_token\":\"fake-token\",\"expires_in\":21599}"
                    : "{\"error\":\"invalid_grant\",\"error_code\":\"KOE320\"}");
        });
        server.createContext("/v2/user/me", ex -> {
            authHeaders.add(ex.getRequestHeaders().getFirst("Authorization") + " " + ex.getRequestURI().getQuery());
            reply(ex, 200, userJson);
        });
        server.start();
        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterEach
    void stopFakeKakao() {
        server.stop(0);
    }

    private KakaoOAuthClient client(String secret) {
        return new KakaoOAuthClient("rest-key", secret, "http://localhost:5173/api/auth/kakao/callback", baseUrl,
                baseUrl);
    }

    private static void reply(HttpExchange ex, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "application/json;charset=utf-8");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = ex.getResponseBody()) {
            out.write(bytes);
        }
    }

    @Test
    void 로그인_주소에_필요한_값이_다_들어간다() {
        String url = client("").authorizeUrl("abc123");

        assertThat(url).startsWith(baseUrl + "/oauth/authorize?")
                .contains("response_type=code", "client_id=rest-key", "state=abc123")
                .contains("redirect_uri=http://localhost:5173/api/auth/kakao/callback"); // :, / 는 쿼리에서 그대로 둬도 됨
    }

    @Test
    void 코드로_토큰을_받고_사용자_정보를_우리_모양으로_바꾼다() {
        userJson = """
                {"id":3456789012,"connected_at":"2026-11-18T01:00:00Z",
                 "kakao_account":{"profile_nickname_needs_agreement":false,
                   "profile":{"nickname":"책읽는사람","profile_image_url":"https://k.kakaocdn.net/p.jpg",
                              "thumbnail_image_url":"https://k.kakaocdn.net/t.jpg","is_default_image":false}}}
                """;

        KakaoProfile profile = client("secret-1").fetchProfile("code-1");

        assertThat(profile).isEqualTo(new KakaoProfile("3456789012", "책읽는사람", "https://k.kakaocdn.net/p.jpg"));
        // 토큰 요청: form 형식, 필요한 값 + 시크릿
        assertThat(tokenRequestBodies.get(0))
                .contains("grant_type=authorization_code", "client_id=rest-key", "code=code-1",
                        "client_secret=secret-1");
        // 사용자 정보 요청: 받은 토큰 + https 사진 옵션
        assertThat(authHeaders.get(0)).isEqualTo("Bearer fake-token secure_resource=true");
    }

    @Test
    void 시크릿이_비어_있으면_보내지_않는다() {
        userJson = "{\"id\":1}";

        client("").fetchProfile("code-1");

        assertThat(tokenRequestBodies.get(0)).doesNotContain("client_secret");
    }

    @Test
    void 닉네임_사진_동의를_안_했거나_기본_사진이면_null() {
        userJson = "{\"id\":1}"; // kakao_account 자체가 없음
        assertThat(client("").fetchProfile("c")).isEqualTo(new KakaoProfile("1", null, null));

        userJson = "{\"id\":2,\"kakao_account\":{\"profile\":{\"nickname\":\"a\","
                + "\"profile_image_url\":\"https://k.kakaocdn.net/default.jpg\",\"is_default_image\":true}}}";
        assertThat(client("").fetchProfile("c")).isEqualTo(new KakaoProfile("2", "a", null));
    }

    @Test
    void 카카오가_오류를_주면_EXTERNAL_API_ERROR() {
        tokenStatus = 400; // 코드 만료·키 틀림 같은 경우

        assertThatThrownBy(() -> client("").fetchProfile("old-code"))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.EXTERNAL_API_ERROR);
    }
}
