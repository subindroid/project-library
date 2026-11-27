package com.mercury.backend.auth.controller;

import java.time.Clock;
import java.time.LocalDateTime;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.mercury.backend.auth.domain.VerificationPurpose;
import com.mercury.backend.auth.dto.CheckResult;
import com.mercury.backend.auth.dto.EmailCodeSendRequest;
import com.mercury.backend.auth.dto.EmailCodeSendResponse;
import com.mercury.backend.auth.dto.EmailCodeVerifyRequest;
import com.mercury.backend.auth.dto.EmailCodeVerifyResponse;
import com.mercury.backend.auth.dto.LoginRequest;
import com.mercury.backend.auth.dto.PasswordResetRequest;
import com.mercury.backend.auth.dto.ReauthRequest;
import com.mercury.backend.auth.dto.SignupRequest;
import com.mercury.backend.auth.service.EmailAuthService;
import com.mercury.backend.auth.service.EmailCheckService;
import com.mercury.backend.auth.service.EmailVerificationService;
import com.mercury.backend.auth.service.ReauthService;
import com.mercury.backend.auth.service.ReauthSession;
import com.mercury.backend.auth.service.SessionLoginService;
import com.mercury.backend.auth.service.VerifiedEmailSession;
import com.mercury.backend.global.common.ApiResponse;
import com.mercury.backend.member.domain.Member;
import com.mercury.backend.member.dto.MeResponse;
import com.mercury.backend.member.service.NicknameService;
import com.mercury.backend.auth.dto.PasswordResetRequest;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/* 이메일 가입·로그인 API (API-AUTH). 로그아웃만 회원, 나머지는 누구나 */
@RestController
@RequiredArgsConstructor
public class AuthController {

    private final EmailCheckService emailCheckService;
    private final NicknameService nicknameService;
    private final EmailVerificationService emailVerificationService;
    private final EmailAuthService emailAuthService;
    private final SessionLoginService sessionLoginService;
    private final ReauthService reauthService;   // [6.7]
    private final Clock clock;                   // [6.7] 본인 확인한 시각 (TimeConfig의 서울 시계)

    /* API-AUTH-07 GET /api/auth/email-check?email=… */
    @GetMapping("/api/auth/email-check")
    public ApiResponse<CheckResult> checkEmail(@RequestParam String email) {
        return ApiResponse.ok(CheckResult.of(emailCheckService.check(email)));
    }

    /* API-AUTH-08 GET /api/auth/nickname-check?nickname=… (로그인했으면 내 닉네임은 AVAILABLE) */
    @GetMapping("/api/auth/nickname-check")
    public ApiResponse<CheckResult> checkNickname(@RequestParam String nickname,
            @AuthenticationPrincipal Long memberId) {
        return ApiResponse.ok(CheckResult.of(nicknameService.check(nickname, memberId)));
    }

    /* API-AUTH-10 POST /api/auth/email-codes 인증 코드 보내기 */
    @PostMapping("/api/auth/email-codes")
    public ApiResponse<EmailCodeSendResponse> sendCode(@Valid @RequestBody EmailCodeSendRequest request) {
        return ApiResponse.ok(emailVerificationService.sendCode(request.email(), request.purpose()));
    }

    /* API-AUTH-11 POST /api/auth/email-codes/verify 인증 코드 확인 → 맞으면 세션에 "인증한 이메일" 적기 */
    @PostMapping("/api/auth/email-codes/verify")
    public ApiResponse<EmailCodeVerifyResponse> verifyCode(@Valid @RequestBody EmailCodeVerifyRequest request,
            HttpSession session) {
        String email = emailVerificationService.verifyCode(request.email(), request.purpose(), request.code());
        VerifiedEmailSession.save(session, request.purpose(), email);
        return ApiResponse.ok(new EmailCodeVerifyResponse(true));
    }

    /* API-AUTH-04 POST /api/auth/signup 가입 마무리 → 바로 로그인 */
    @PostMapping("/api/auth/signup")
    public ApiResponse<MeResponse> signup(@Valid @RequestBody SignupRequest request,
            HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        HttpSession session = httpRequest.getSession();
        String verifiedEmail = VerifiedEmailSession.get(session, VerificationPurpose.SIGNUP);

        Member member = emailAuthService.signup(request, verifiedEmail);

        VerifiedEmailSession.clear(session, VerificationPurpose.SIGNUP);   // 다 썼으니 지움
        sessionLoginService.login(member, httpRequest, httpResponse);
        return ApiResponse.ok(MeResponse.from(member));
    }

    /* API-AUTH-05 POST /api/auth/login 이메일 로그인 */
    @PostMapping("/api/auth/login")
    public ApiResponse<MeResponse> login(@Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        Member member = emailAuthService.login(request.email(), request.password());
        sessionLoginService.login(member, httpRequest, httpResponse);
        return ApiResponse.ok(MeResponse.from(member));
    }

    /* API-AUTH-12 POST /api/auth/password-reset 새 비밀번호 저장 (로그인은 안 시킴 → 화면이 S6로) */
    @PostMapping("/api/auth/password-reset")
    public ApiResponse<Void> resetPassword(@Valid @RequestBody PasswordResetRequest request,
            HttpSession session) {
        String verifiedEmail = VerifiedEmailSession.get(session, VerificationPurpose.PASSWORD_RESET);

        emailAuthService.resetPassword(request, verifiedEmail);

        VerifiedEmailSession.clear(session, VerificationPurpose.PASSWORD_RESET);   // 다 썼으니 지움
        return ApiResponse.ok(null);
    }

    /*
     * [6.7] API-AUTH-09 POST /api/auth/reauth 본인 확인 (이메일 회원: 비밀번호)
     * 맞으면 세션에 "회원 N번이 지금 확인함"을 적어요 → 10분 안에 내 정보 수정, 5분 안에 탈퇴 가능
     * 응답 data는 null [제안] (화면은 200이면 다음 화면으로)
     */
    @PostMapping("/api/auth/reauth")
    public ApiResponse<Void> reauth(@Valid @RequestBody ReauthRequest request,
            @AuthenticationPrincipal Long memberId, HttpSession session) {
        reauthService.checkPassword(memberId, request.password());     // 틀리면 여기서 오류 → 아래 줄은 안 감
        ReauthSession.mark(session, memberId, LocalDateTime.now(clock));
        return ApiResponse.ok(null);
    }

    /* API-AUTH-06 POST /api/auth/logout 로그아웃 (회원만: SecurityConfig에 한 줄) */
    @PostMapping("/api/auth/logout")
    public ApiResponse<Void> logout(HttpServletRequest httpRequest) {
        sessionLoginService.logout(httpRequest);
        return ApiResponse.ok(null);
    }
}