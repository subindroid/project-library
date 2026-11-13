package com.mercury.backend.member.domain;

import java.time.LocalDateTime;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.mercury.backend.global.common.BaseTimeEntity;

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
 * member: 회원 (ERD v9 4-1)
 * - 카카오 회원: provider_id(카카오 회원번호) 있음, email과 password 없음
 * - 이메일 회원: provider_id 없음, email과 password 있음
 * - 탈퇴는 행을 지우지 않고 withdrawn = TRUE + 개인정보 비우기 (MEM-05)
 * - 로그인 5번 틀리면 5분 잠금: failed_login_count, locked_until (NFR-08)
 * - 기본값이 있는 칸은 DB DEFAULT와 같게 자바에서도 채워 둠 (Library와 같은 이유: JPA는 모든 칸을 직접 넣음)
 * - 만드는 메서드(가입)·바꾸는 메서드(잠금 등)는 5.5 가입·로그인 단계에서 추가
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Member extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    private Provider provider;

    private String providerId;          // 카카오 회원번호 (이메일 회원은 null)

    private String email;               // 이메일 회원만, 탈퇴하면 null

    private String password;            // BCrypt 해시 ({bcrypt}$2a$...). 원래 비밀번호는 절대 저장 안 함

    private String nickname;            // 20자, 같은 닉네임 불가(UQ)

    @Enumerated(EnumType.STRING)
    private Gender gender;

    @Enumerated(EnumType.STRING)
    private AgeGroup ageGroup;

    @Enumerated(EnumType.STRING)
    private ProfileType profileType = ProfileType.HORONGI;     // DB DEFAULT 'HORONGI'

    @Column(columnDefinition = "CHAR(7)")                        // DB가 CHAR(7)이라 (없으면 validate가 VARCHAR를 기대)
    private String profileColor;        // "#FFB84D"

    private String profileImageUrl;

    @Enumerated(EnumType.STRING)
    private Role role = Role.USER;                               // DB DEFAULT 'USER'

    private LocalDateTime termsAgreedAt; // 약관 동의 시점

    private boolean pushEventEnabled = true;
    private boolean pushPopularEnabled = true;
    private boolean pushReviewEnabled = true;

    private boolean withdrawn;          // 탈퇴여부 (기본 false)
    private LocalDateTime withdrawnAt; // 탈퇴ㅗ 시점

    @JdbcTypeCode(SqlTypes.TINYINT)    // DB 칸이 TINYINT라서 (LibraryHours.weekday와 같은 이유)
    private int failedLoginCount;       // 연속으로 틀린 횟수 0~5

    private LocalDateTime lockedUntil;  // 이 시각까지 이메일 로그인 잠금
}