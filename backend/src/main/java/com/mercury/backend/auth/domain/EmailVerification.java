package com.mercury.backend.auth.domain;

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
 * - 코드 원문은 저장 안 함. SHA-256 해시(64자)만
 * - 규칙: 6자리, 10분 유효, 60초 안에 재발송 막기, 5번 틀리면 그 코드 못 씀 → 5.5·5.6에서 메서드 추가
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
    private String codeHash; // SHA-256. 늘 64글자

    @JdbcTypeCode(SqlTypes.TINYINT)
    private int failCount; // 해당 코드 입력이 틀린 횟수 

    private LocalDateTime sentAt;       // 보낸 시각 (60초 재발송 막기)

    private LocalDateTime expiresAt;    // 보낸 시각 + 10분

    private LocalDateTime verifiedAt;   // 인증 끝난 시각 (null = 아직)
}