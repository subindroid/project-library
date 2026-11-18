package com.mercury.backend.auth.controller;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.mercury.backend.auth.dto.KakaoSignupRequest;
import com.mercury.backend.auth.service.KakaoAuthService;
import com.mercury.backend.auth.service.KakaoSession;
import com.mercury.backend.auth.service.SessionLoginService;
import com.mercury.backend.external.kakao.KakaoLoginClient;
import com.mercury.backend.external.kakao.KakaoProfile;
import com.mercury.backend.global.common.ApiResponse;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.member.domain.Member;
import com.mercury.backend.member.dto.MeResponse;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/*
 * 카카오 로그인 API (API-AUTH-01·02·03). AuthController와 나눈 이유: 이메일 쪽 파일과 안 겹치게(충돌 줄이기)
 *
 * 01, 02는 JSON이 아니라 "브라우저 이동(302)"이에요.
 *   프론트는 axios가 아니라 window.location.href = '/api/auth/kakao/login' 으로 부름
 *   서버가 보내는 곳: 성공 "/", 처음 온 사람 "/signup/extra?nickname=…", 실패 "/login?error=kakao"
 * 03은 보통 API처럼 JSON (CSRF 헤더 필요)
 */
@Slf4j
@RestController
@RequiredArgsConstructor
public class KakaoAuthController {

    static final String HOME = "/";
    static final String SIGNUP_EXTRA = "/signup/extra"; // S7 추가 정보 (프론트 라우터 주소)
    static final String LOGIN_FAILED = "/login?error=kakao";

    private final KakaoLoginClient kakaoLoginClient;
    private final KakaoAuthService kakaoAuthService;
    private final SessionLoginService sessionLoginService;

    /* API-AUTH-01 GET /api/auth/kakao/login → 카카오 로그인 화면으로 */
    @GetMapping("/api/auth/kakao/login")
    public void login(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String state = KakaoSession.newState(request.getSession()); // 세션이 없으면 만들어서(쿠키 생김) 적음
        response.sendRedirect(kakaoLoginClient.authorizeUrl(state));
    }

    /*
     * API-AUTH-02 GET /api/auth/kakao/callback?code=…&state=… (카카오가 브라우저를 여기로 돌려보냄)
     * 취소하면 ?error=access_denied 로 옴
     */
    @GetMapping("/api/auth/kakao/callback")
    public void callback(@RequestParam(required = false) String code,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String error,
            HttpServletRequest request, HttpServletResponse response) throws IOException {
        HttpSession session = request.getSession();

        // 1. state 비교 (다르면 우리 서버가 시작한 로그인이 아님) + 취소·오류
        if (!KakaoSession.checkAndClearState(session, state) || error != null || code == null) {
            response.sendRedirect(LOGIN_FAILED);
            return;
        }

        // 2. code → 카카오 정보 (실패하면 EXTERNAL_API_ERROR)
        KakaoProfile profile;
        try {
            profile = kakaoLoginClient.fetchProfile(code);
        } catch (BusinessException e) {
            response.sendRedirect(LOGIN_FAILED);
            return;
        }

        // 3. 이미 회원 → 로그인하고 홈으로
        Optional<Member> member = kakaoAuthService.findMember(profile);
        if (member.isPresent()) {
            sessionLoginService.login(member.get(), request, response);
            response.sendRedirect(HOME);
            return;
        }

        // 4. 처음 → 가입 대기 적고 S7로. 카카오 닉네임은 미리 채우기용으로만 넘김
        KakaoSession.savePending(session, profile);
        String nickname = profile.nickname() == null ? "" : profile.nickname();
        response.sendRedirect(SIGNUP_EXTRA + "?nickname=" + URLEncoder.encode(nickname, StandardCharsets.UTF_8));
    }

    /* API-AUTH-03 POST /api/auth/kakao/signup 카카오 가입 마무리 → 바로 로그인 */
    @PostMapping("/api/auth/kakao/signup")
    public ApiResponse<MeResponse> signup(@Valid @RequestBody KakaoSignupRequest request,
            HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        HttpSession session = httpRequest.getSession();

        Member member = kakaoAuthService.signup(request, KakaoSession.getPending(session));

        KakaoSession.clearPending(session); // 다 썼으니 지움
        sessionLoginService.login(member, httpRequest, httpResponse);
        return ApiResponse.ok(MeResponse.from(member));
    }
}