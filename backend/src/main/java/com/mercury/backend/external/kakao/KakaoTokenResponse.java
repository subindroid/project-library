package com.mercury.backend.external.kakao;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/*
 * 카카오 토큰 받기 응답 (POST <https://kauth.kakao.com/oauth/token>)
 * 우리는 access_token만 씀. 사용자 정보 받는 데 한 번 쓰고 버림 (DB·세션에 저장 안 함, API v2 0-4)
 * @JsonIgnoreProperties(ignoreUnknown = true): refresh_token 등 안 쓰는 칸은 무시
 */
@JsonIgnoreProperties(ignoreUnknown = true)
record KakaoTokenResponse(@JsonProperty("access_token") String accessToken) {
}