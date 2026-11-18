package com.mercury.backend.auth.service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.auth.domain.EmailVerification;
import com.mercury.backend.auth.domain.VerificationPurpose;
import com.mercury.backend.auth.dto.EmailCodeSendResponse;
import com.mercury.backend.auth.repository.EmailVerificationRepository;
import com.mercury.backend.external.mail.MailClient;
import com.mercury.backend.global.config.TimeConfig;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.member.service.MemberService;

import lombok.RequiredArgsConstructor;

/*
 * 이메일 인증 코드 보내기(API-AUTH-10)·확인(API-AUTH-11)
 * 가입(SIGNUP)과 비밀번호 찾기(PASSWORD_RESET, 5.6)가 같이 씀
 */
@Service
@RequiredArgsConstructor
public class EmailVerificationService {

    private final EmailVerificationRepository verificationRepository;
    private final MemberService memberService;
    private final MailClient mailClient;
    private final VerificationCodeHasher codeHasher;   // 11/18: 비밀 키 + 이메일 섞은 해시
    private final Clock clock;

    /* API-AUTH-10 코드 보내기 */
    @Transactional
    public EmailCodeSendResponse sendCode(String rawEmail, VerificationPurpose purpose) {
        String email = EmailRules.normalize(rawEmail);
        if (!EmailRules.isValid(email)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", "email"));
        }
        LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);   // DB DATETIME은 초까지라 맞춤
        boolean memberExists = memberService.existsByEmail(email);   // 탈퇴 회원·카카오 회원은 email이 null이라 false

        // 1) 가입인데 이미 회원 → 409
        if (purpose == VerificationPurpose.SIGNUP && memberExists) {
            throw new BusinessException(ErrorCode.EMAIL_DUPLICATED);
        }

        // 2) 비밀번호 찾기인데 그런 회원 없음 → 아래 3)·4)는 회원과 똑같이 하고, 메일만 안 보냄 (MEM-06)
        //    11/18 고침: 전에는 저장 없이 200만 줘서, 60초 안에 다시 누르면 회원만 429가 나와 가입 여부가 드러났음
        //    → 아무도 모르는 코드로 줄을 만들어 두면 429·"코드가 맞지 않아요"까지 회원과 똑같이 나옴
        boolean sendMail = !(purpose == VerificationPurpose.PASSWORD_RESET && !memberExists);

        // 3) 60초 안에 또 → 429 + 몇 초 뒤에 되는지
        EmailVerification verification = verificationRepository.findByEmailAndPurpose(email, purpose).orElse(null);
        if (verification != null && !verification.canResend(now)) {
            long waitMillis = Duration.between(now, verification.resendAvailableAt()).toMillis();
            long waitSeconds = (waitMillis + 999) / 1000;   // 0.3초 남아도 1초로 올림
            throw new BusinessException(ErrorCode.RESEND_TOO_SOON, Map.of("retryAfterSeconds", waitSeconds));
        }

        // 4) 새 코드 → 해시만 저장 (HMAC, 코드 원문은 저장 안 함) (처음이면 새 줄, 아니면 덮어쓰기)
        //    회원이 아니면 코드를 메일로 안 보내니 아무도 모름 → 이 줄로는 인증을 통과할 수 없음
        String code = VerificationCode.generate();
        String codeHash = codeHasher.hash(purpose, email, code);
        if (verification == null) {
            verification = verificationRepository.save(EmailVerification.create(email, purpose, codeHash, now));
        } else {
            verification.renew(codeHash, now);   // 바뀐 값은 트랜잭션이 끝날 때 UPDATE (더티 체킹)
        }

        // 5) 메일 보내기. 실패하면 MailClient가 502를 던지고 → 위 저장도 같이 취소(롤백)
        if (sendMail) {
            mailClient.send(email, subject(purpose), body(code));
        }

        return toResponse(verification.getExpiresAt(), verification.resendAvailableAt());
    }

    /*
     * API-AUTH-11 코드 확인. 맞으면 인증한 이메일(소문자)을 돌려줌 → 컨트롤러가 세션에 적음
     * noRollbackFor: 틀렸을 때 오류를 던져도 "틀린 횟수 +1"은 DB에 남겨야 해서
     *   (그냥 @Transactional이면 오류가 나면 바꾼 것이 전부 취소 → 몇 번을 틀려도 0번)
     */
    @Transactional(noRollbackFor = BusinessException.class)
    public String verifyCode(String rawEmail, VerificationPurpose purpose, String code) {
        String email = EmailRules.normalize(rawEmail);
        LocalDateTime now = LocalDateTime.now(clock);

        EmailVerification verification = verificationRepository.findByEmailAndPurpose(email, purpose)
                .orElseThrow(() -> new BusinessException(ErrorCode.CODE_EXPIRED));   // 받은 적 없음

        if (!verification.isUsable(now)) {
            throw new BusinessException(ErrorCode.CODE_EXPIRED);   // 10분 지남 또는 5번 틀림
        }

        if (!codeHasher.matches(purpose, email, code, verification.getCodeHash())) {
            int remainingTries = verification.recordFailure();
            throw new BusinessException(ErrorCode.CODE_MISMATCH, Map.of("remainingTries", remainingTries));
        }

        verification.markVerified(now);
        return email;
    }

    private EmailCodeSendResponse toResponse(LocalDateTime expiresAt, LocalDateTime resendAvailableAt) {
        return new EmailCodeSendResponse(toSeoul(expiresAt), toSeoul(resendAvailableAt));
    }

    private static OffsetDateTime toSeoul(LocalDateTime time) {
        return time.atZone(TimeConfig.SEOUL).toOffsetDateTime();   // "2026-11-13T14:10:00+09:00"
    }

    private static String subject(VerificationPurpose purpose) {
        return purpose == VerificationPurpose.SIGNUP
                ? "[서로] 가입 인증 코드"
                : "[서로] 비밀번호 찾기 인증 코드";
    }

    private static String body(String code) {
        return """
                서로 인증 코드: %s

                10분 안에 화면에 입력해 주세요.
                직접 요청하지 않았다면 이 메일은 무시해 주세요.
                """.formatted(code);
    }
}