package com.mercury.backend.auth.domain;

import java.time.Duration;
import java.time.LocalDateTime;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/*
 * email_verification: 이메일 인증 코드 (ERD v9 4-25)
 * - 아직 회원이 아닌 사람도 쓰니까 member가 아니라 auth 패키지 (패키지 개편안 1104 ②)
 * - (email, purpose)마다 한 줄. 다시 보내면 새 줄이 아니라 이 줄을 덮어씀(UQ)
 * - 코드 원문은 저장 안 함. HMAC-SHA256 해시(64자)만 (11/18 멘토링 #6, VerificationCodeHasher)
 * - 규칙: 6자리, 10분 유효, 60초 안에 재발송 막기, 5번 틀리면 그 코드 못 씀 (API-AUTH-10·11)
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class EmailVerification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String email;

    @Enumerated(EnumType.STRING)
    private VerificationPurpose purpose;

    @Column(columnDefinition = "CHAR(64)")
    private String codeHash; // HMAC-SHA256. 늘 64글자

    @JdbcTypeCode(SqlTypes.TINYINT)
    private int failCount; // 해당 코드 입력이 틀린 횟수 

    private LocalDateTime sentAt;       // 보낸 시각 (60초 재발송 막기)

    private LocalDateTime expiresAt;    // 보낸 시각 + 10분

    private LocalDateTime verifiedAt;   // 인증 끝난 시각 (null = 아직)

    // ===== 규칙 숫자 (API v2 AUTH-10·11) =====
    public static final Duration VALID_FOR = Duration.ofMinutes(10);   // 코드 유효 시간
    public static final Duration RESEND_GAP = Duration.ofSeconds(60);  // 다시 보내기까지 기다릴 시간
    public static final int MAX_FAILS = 5;                             // 이만큼 틀리면 그 코드는 끝

    /* 처음 보낼 때: 새 줄 만들기 */
    public static EmailVerification create(String email, VerificationPurpose purpose,
            String codeHash, LocalDateTime now) {
        EmailVerification v = new EmailVerification();
        v.email = email;
        v.purpose = purpose;
        v.renew(codeHash, now);
        return v;
    }

    /* 다시 보낼 때: 같은 줄을 새 코드로 덮어쓰기 (틀린 횟수·인증 시각도 처음으로) */
    public void renew(String codeHash, LocalDateTime now) {
        this.codeHash = codeHash;
        this.failCount = 0;
        this.sentAt = now;
        this.expiresAt = now.plus(VALID_FOR);
        this.verifiedAt = null;
    }

    /* 다시 보낼 수 있는 시각 = 보낸 시각 + 60초 */
    public LocalDateTime resendAvailableAt() {
        return sentAt.plus(RESEND_GAP);
    }

    /* 지금 다시 보내도 되나 */
    public boolean canResend(LocalDateTime now) {
        return !now.isBefore(resendAvailableAt());
    }

    /* 이 코드를 아직 쓸 수 있나 (10분 안 + 5번 안 틀림) */
    public boolean isUsable(LocalDateTime now) {
        return now.isBefore(expiresAt) && failCount < MAX_FAILS;
    }

    /* 틀림 1번 기록하고, 남은 기회를 돌려줌 */
    public int recordFailure() {
        this.failCount++;
        return MAX_FAILS - failCount;
    }

    /* 맞음 */
    public void markVerified(LocalDateTime now) {
        this.verifiedAt = now;
    }

    /* 인증을 끝냈고, 그게 limit 안쪽인가 (가입 마무리는 30분 안) */
    public boolean isVerifiedWithin(LocalDateTime now, Duration limit) {
        return verifiedAt != null && now.isBefore(verifiedAt.plus(limit));
    }
}