package com.mercury.backend.external.kakao;

/*
 * 카카오 로그인에 필요한 일 2개 (API-AUTH-01·02)
 * 인터페이스로 둔 이유: 테스트에서 진짜 카카오 대신 가짜를 끼우기 쉽게 (Mockito는 인터페이스만, 11/13 수빈 PC 규칙)
 * 진짜 구현은 KakaoOAuthClient
 */
public interface KakaoLoginClient {

    /* 카카오 로그인 화면 주소 (브라우저를 여기로 보냄). state = CSRF 막기용 무작위 글자 */
    String authorizeUrl(String state);

    /* 콜백으로 받은 code → 토큰 → 사용자 정보. 실패하면 BusinessException(EXTERNAL_API_ERROR) */
    KakaoProfile fetchProfile(String code);
}