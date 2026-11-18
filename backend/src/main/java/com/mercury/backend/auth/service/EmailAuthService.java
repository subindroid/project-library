package com.mercury.backend.auth.service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Map;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.auth.domain.EmailVerification;
import com.mercury.backend.auth.domain.VerificationPurpose;
import com.mercury.backend.auth.dto.PasswordResetRequest;
import com.mercury.backend.auth.dto.SignupRequest;
import com.mercury.backend.auth.repository.EmailVerificationRepository;
import com.mercury.backend.global.config.TimeConfig;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.member.domain.AgeGroup;
import com.mercury.backend.member.domain.Gender;
import com.mercury.backend.member.domain.Member;
import com.mercury.backend.member.service.MemberService;
import com.mercury.backend.member.service.NicknameService;
import com.mercury.backend.auth.dto.PasswordResetRequest;

import lombok.RequiredArgsConstructor;

/*
 * 이메일 가입 마무리(API-AUTH-04) + 이메일 로그인(API-AUTH-05)
 * 이름은 패키지 개편안 1104의 EmailAuthService를 따름
 * 세션 로그인(쿠키)은 여기서 안 하고 컨트롤러가 SessionLoginService로 이어서 함
 */
@Service
@RequiredArgsConstructor
public class EmailAuthService {

    static final Duration VERIFIED_VALID_FOR = Duration.ofMinutes(30);   // 인증하고 30분 안에 가입 [제안]

    private final MemberService memberService;
    private final NicknameService nicknameService;
    private final EmailVerificationRepository verificationRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    /*
     * API-AUTH-04 가입 마무리
     * 검사 순서 (API v2): ① 인증한 이메일 맞나 ② 비밀번호 모양 ③ 닉네임 ④ 성별·연령대 ⑤ 필수 약관
     * 다 통과하면 member 저장 → 인증 줄 삭제
     * verifiedEmailInSession: 이 브라우저가 코드를 맞힌 이메일 (VerifiedEmailSession). 없으면 null
     */
    @Transactional
    public Member signup(SignupRequest request, String verifiedEmailInSession) {
        String email = EmailRules.normalize(request.email());
        LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);

        // ① 인증: 세션에 적힌 이메일과 같고 + DB에도 30분 안에 인증한 기록이 있어야 함
        if (verifiedEmailInSession == null || !verifiedEmailInSession.equals(email)) {
            throw new BusinessException(ErrorCode.EMAIL_NOT_VERIFIED);
        }
        EmailVerification verification = verificationRepository
                .findByEmailAndPurpose(email, VerificationPurpose.SIGNUP)
                .filter(v -> v.isVerifiedWithin(now, VERIFIED_VALID_FOR))
                .orElseThrow(() -> new BusinessException(ErrorCode.EMAIL_NOT_VERIFIED));
        if (memberService.existsByEmail(email)) {   // 인증한 뒤에 다른 탭에서 먼저 가입했을 수도
            throw new BusinessException(ErrorCode.EMAIL_DUPLICATED);
        }

        // ② 비밀번호 8~64자, 영문+숫자
        if (!PasswordRules.isValid(request.password())) {
            throw invalid("password");
        }

        // ③ 닉네임 (모양·금칙어·중복). 통과하면 앞뒤 공백 뺀 닉네임
        String nickname = nicknameService.validate(request.nickname());

        // ④ ALL은 인기 순위 전용이라 가입 때는 못 고름
        if (request.gender() == Gender.ALL) {
            throw invalid("gender");
        }
        if (request.ageGroup() == AgeGroup.ALL) {
            throw invalid("ageGroup");
        }

        // ⑤ 필수 약관 3개
        if (!request.agreements().allRequiredAgreed()) {
            throw invalid("agreements");
        }

        Member member = memberService.register(Member.createLocal(
                email,
                passwordEncoder.encode(request.password()),   // {bcrypt}$2a$10$... 로 저장
                nickname,
                request.gender(),
                request.ageGroup(),
                request.agreements().push(),
                now));
        verificationRepository.delete(verification);   // 다 쓴 인증 줄은 지움
        return member;
    }

    /*
     * API-AUTH-05 이메일 로그인 + 5번 틀리면 5분 잠금 (NFR-08)
     *
     *  잠겨 있음              → 423 LOGIN_LOCKED + lockedUntil (비밀번호가 맞아도)
     *  이메일 없음·탈퇴       → 401 LOGIN_FAILED
     *  비밀번호 틀림 1~4번째  → 401 LOGIN_FAILED (남은 횟수는 안 알려 줌)
     *  비밀번호 틀림 5번째    → 5분 잠금, 횟수 0으로, 423 LOGIN_LOCKED
     *  맞음                   → 횟수·잠금 지우고 회원 돌려줌
     *
     * noRollbackFor: 틀린 횟수·잠금 시각은 오류를 던져도 DB에 남아야 해서
     *   (그냥 @Transactional이면 오류가 나면 바꾼 것이 전부 취소 → 몇 번을 틀려도 0번)
     */
    @Transactional(noRollbackFor = BusinessException.class)
    public Member login(String rawEmail, String password) {
        String email = EmailRules.normalize(rawEmail);
        LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);

        Member member = memberService.findActiveByEmail(email)
                .orElseThrow(() -> new BusinessException(ErrorCode.LOGIN_FAILED));

        if (member.isLocked(now)) {
            throw locked(member);
        }

        if (!passwordEncoder.matches(password, member.getPassword())) {
            boolean justLocked = member.recordLoginFailure(now);   // 바뀐 값은 트랜잭션 끝날 때 UPDATE
            if (justLocked) {
                throw locked(member);
            }
            throw new BusinessException(ErrorCode.LOGIN_FAILED);
        }

        member.resetLoginFailures();
        return member;
    }
    
    /*
     * API-AUTH-12 비밀번호 찾기 → 새 비밀번호 저장
     * 검사 순서 (API v2): ① 인증한 이메일 맞나(PASSWORD_RESET, 30분 안) ② 새 비밀번호 모양
     * 통과하면 비밀번호 덮어쓰기 + 잠금 풀기 → 인증 줄 삭제. 로그인은 안 시킴 (화면이 S6로)
     * verifiedEmailInSession: 이 브라우저가 PASSWORD_RESET 코드를 맞힌 이메일. 없으면 null
     */
    @Transactional
    public void resetPassword(PasswordResetRequest request, String verifiedEmailInSession) {
        String email = EmailRules.normalize(request.email());
        LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);

        // ① 가입 때와 같은 확인: 세션의 이메일과 같고 + DB에 30분 안에 인증한 기록
        if (verifiedEmailInSession == null || !verifiedEmailInSession.equals(email)) {
            throw new BusinessException(ErrorCode.EMAIL_NOT_VERIFIED);
        }
        EmailVerification verification = verificationRepository
                .findByEmailAndPurpose(email, VerificationPurpose.PASSWORD_RESET)
                .filter(v -> v.isVerifiedWithin(now, VERIFIED_VALID_FOR))
                .orElseThrow(() -> new BusinessException(ErrorCode.EMAIL_NOT_VERIFIED));
        // 인증한 뒤에 탈퇴했을 수도 (회원이 아니면 코드 확인을 통과할 수 없어서 보통은 여기 안 옴)
        Member member = memberService.findActiveByEmail(email)
                .orElseThrow(() -> new BusinessException(ErrorCode.EMAIL_NOT_VERIFIED));

        // ② 비밀번호 8~64자, 영문+숫자 (가입과 같은 규칙, 11/18 결정 그대로)
        if (!PasswordRules.isValid(request.newPassword())) {
            throw invalid("newPassword");
        }

        member.changePassword(passwordEncoder.encode(request.newPassword()));   // 바뀐 값은 트랜잭션 끝날 때 UPDATE
        verificationRepository.delete(verification);   // 다 쓴 인증 줄은 지움
    }

    private static BusinessException invalid(String field) {
        return new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", field));
    }

    private static BusinessException locked(Member member) {
        // 화면이 남은 시간(mm:ss)을 보여 주려고 잠금 끝나는 시각을 같이 보냄
        return new BusinessException(ErrorCode.LOGIN_LOCKED,
                Map.of("lockedUntil", member.getLockedUntil().atZone(TimeConfig.SEOUL).toOffsetDateTime()));
    }
}