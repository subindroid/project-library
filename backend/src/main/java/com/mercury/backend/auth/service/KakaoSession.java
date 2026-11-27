package com.mercury.backend.auth.service;

import java.io.Serializable;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import com.mercury.backend.external.kakao.KakaoProfile;

import jakarta.servlet.http.HttpSession;

/*
 * 카카오 로그인 중에 세션에 잠깐 적어 두는 값 2개 (VerifiedEmailSession과 같은 방식)
 *
 * 1) state: 카카오로 보내기 전에 무작위 글자를 만들어 적어 두고, 콜백에서 같은지 비교
 *    → 남이 만든 콜백 주소를 눌러서 남의 카카오 계정으로 로그인되는 것(CSRF)을 막음 (카카오 문서 권장)
 * 2) 가입 대기: 처음 온 카카오 회원의 번호·닉네임·사진. S7에서 가입 마무리(AUTH-03) 때 꺼냄
 *    → 요청 본문에 카카오 번호를 받지 않는 이유: 남의 번호를 적어 가입하는 걸 막으려고
 *
 * Serializable: 배포 때 세션을 DB에 저장(Spring Session JDBC, R2)하면 세션 값은 바이트로 바뀌어야 해서
 */
public final class KakaoSession {

    private static final String STATE = "KAKAO_STATE";
    private static final String PENDING = "KAKAO_PENDING_SIGNUP";
    private static final String REAUTH = "KAKAO_REAUTH";   // [6.7] 이번 카카오 로그인은 "본인 확인용"이라는 표시
    private static final SecureRandom RANDOM = new SecureRandom();

    /* 가입 대기 정보 (세션에 넣는 모양) */
    public record Pending(String kakaoId, String nickname, String profileImageUrl) implements Serializable {

        static Pending from(KakaoProfile profile) {
            return new Pending(profile.kakaoId(), profile.nickname(), profile.profileImageUrl());
        }
    }

    private KakaoSession() {
    }

    // ===== state =====

    /* 새 state 만들어 세션에 적고 돌려줌 ("Zk3...": 32바이트 무작위, 주소에 써도 되는 글자만) */
    public static String newState(HttpSession session) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String state = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        session.setAttribute(STATE, state);
        return state;
    }

    /* 콜백의 state가 세션 값과 같은가. 한 번 쓰면 지움(같은 state 재사용 막기) */
    public static boolean checkAndClearState(HttpSession session, String state) {
        String saved = (String) session.getAttribute(STATE);
        session.removeAttribute(STATE);
        if (saved == null || state == null) {
            return false;
        }
        return MessageDigest.isEqual(saved.getBytes(StandardCharsets.UTF_8), state.getBytes(StandardCharsets.UTF_8));
    }

    // ===== 가입 대기 =====

    public static void savePending(HttpSession session, KakaoProfile profile) {
        session.setAttribute(PENDING, Pending.from(profile));
    }

    /* 없으면 null */
    public static Pending getPending(HttpSession session) {
        return (Pending) session.getAttribute(PENDING);
    }

    public static void clearPending(HttpSession session) {
        session.removeAttribute(PENDING);
    }

    // ===== [6.7] 본인 확인용 카카오 로그인 (API-AUTH-01 ?purpose=reauth) =====

    /* 카카오로 보내기 전에: "이번 건 본인 확인" 표시 */
    public static void markReauth(HttpSession session) {
        session.setAttribute(REAUTH, Boolean.TRUE);
    }

    /*
     * 콜백에서: 본인 확인용이었나? 꺼내면서 지움 (한 번만 쓰게)
     * 성공·실패와 상관없이 콜백 맨 앞에서 부르면, 실패한 표시가 다음 로그인까지 남지 않아요
     */
    public static boolean takeReauth(HttpSession session) {
        boolean reauth = Boolean.TRUE.equals(session.getAttribute(REAUTH));
        session.removeAttribute(REAUTH);
        return reauth;
    }
}
