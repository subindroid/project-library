package com.mercury.backend.auth.controller;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.mercury.backend.auth.dto.KakaoSignupRequest;
import com.mercury.backend.auth.service.KakaoAuthService;
import com.mercury.backend.auth.service.KakaoSession;
import com.mercury.backend.auth.service.ReauthService;
import com.mercury.backend.auth.service.ReauthSession;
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
 *
 * [6.7] 본인 확인(API-AUTH-09 카카오 회원): /api/auth/kakao/login?purpose=reauth
 *   같은 카카오 로그인 흐름을 타고, 콜백에서 "지금 로그인한 회원의 카카오 번호와 같은가"만 봐요
 *   보내는 곳 [제안]: 성공 "/me?reauth=ok", 실패·취소 "/me?reauth=fail", 비로그인 "/login"
 *   (화면은 떠나기 전에 "수정하려던 중/탈퇴하려던 중"을 sessionStorage에 적어 두고, 돌아오면 이어서)
 */
@Slf4j
@RestController
@RequiredArgsConstructor
public class KakaoAuthController {

    static final String HOME = "/";
    static final String SIGNUP_EXTRA = "/signup/extra"; // S7 추가 정보 (프론트 라우터 주소)
    static final String LOGIN_FAILED = "/login?error=kakao";
    static final String LOGIN_PAGE = "/login";             // [6.7] 비로그인이 본인 확인을 누름
    static final String REAUTH_OK = "/me?reauth=ok";       // [6.7]
    static final String REAUTH_FAILED = "/me?reauth=fail"; // [6.7]
    static final String PURPOSE_REAUTH = "reauth";         // [6.7] ?purpose= 값

    private final KakaoLoginClient kakaoLoginClient;
    private final KakaoAuthService kakaoAuthService;
    private final SessionLoginService sessionLoginService;
    private final ReauthService reauthService;   // [6.7]
    private final Clock clock;                   // [6.7]

    /*
     * API-AUTH-01 GET /api/auth/kakao/login → 카카오 로그인 화면으로
     * [6.7] ?purpose=reauth 면 본인 확인용 (로그인한 회원만)
     */
    @GetMapping("/api/auth/kakao/login")
    public void login(@RequestParam(required = false) String purpose,
            @AuthenticationPrincipal Long memberId,
            HttpServletRequest request, HttpServletResponse response) throws IOException {
        HttpSession session = request.getSession(); // 세션이 없으면 만들어서(쿠키 생김)
        if (PURPOSE_REAUTH.equals(purpose)) {
            if (memberId == null) {                  // 로그인 안 했으면 본인 확인할 "본인"이 없음
                response.sendRedirect(LOGIN_PAGE);
                return;
            }
            KakaoSession.markReauth(session);
        } else {
            KakaoSession.takeReauth(session);        // 전에 하다 만 본인 확인 표시가 남아 있으면 지움
        }
        String state = KakaoSession.newState(session);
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
            @AuthenticationPrincipal Long memberId,
            HttpServletRequest request, HttpServletResponse response) throws IOException {
        HttpSession session = request.getSession();
        boolean reauth = KakaoSession.takeReauth(session);          // [6.7] 본인 확인용인가 (꺼내면서 지움)
        String failedTo = reauth ? REAUTH_FAILED : LOGIN_FAILED;   // [6.7] 실패하면 보낼 곳

        // 1. state 비교 (다르면 우리 서버가 시작한 로그인이 아님) + 취소·오류
        if (!KakaoSession.checkAndClearState(session, state) || error != null || code == null) {
            response.sendRedirect(failedTo);
            return;
        }

        // 2. code → 카카오 정보 (실패하면 EXTERNAL_API_ERROR)
        KakaoProfile profile;
        try {
            profile = kakaoLoginClient.fetchProfile(code);
        } catch (BusinessException e) {
            response.sendRedirect(failedTo);
            return;
        }

        // [6.7] 본인 확인: 로그인은 이미 돼 있으니 다시 로그인시키지 않고, 같은 카카오 계정인지만 봄
        if (reauth) {
            if (reauthService.isSameKakao(memberId, profile.kakaoId())) {
                ReauthSession.mark(session, memberId, LocalDateTime.now(clock));
                response.sendRedirect(REAUTH_OK);
            } else {
                response.sendRedirect(REAUTH_FAILED);   // 다른 카카오 계정으로 들어옴, 또는 그 사이 로그아웃됨
            }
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