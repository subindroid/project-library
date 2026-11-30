package com.mercury.backend.member.domain;

import java.time.Duration;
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
 * - 이메일 가입(createLocal), 로그인 잠금(isLocked, recordLoginFailure, resetLoginFailures)은 5.5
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

    private String providerId; // 카카오 회원번호 (이메일 회원은 null)

    private String email; // 이메일 회원만, 탈퇴하면 null

    private String password; // BCrypt 해시 ({bcrypt}$2a$...). 원래 비밀번호는 절대 저장 안 함

    private String nickname; // 20자, 같은 닉네임 불가(UQ)

    @Enumerated(EnumType.STRING)
    private Gender gender;

    @Enumerated(EnumType.STRING)
    private AgeGroup ageGroup;

    @Enumerated(EnumType.STRING)
    private ProfileType profileType = ProfileType.HORONGI; // DB DEFAULT 'HORONGI'

    @Column(columnDefinition = "CHAR(7)") // DB가 CHAR(7)이라 (없으면 validate가 VARCHAR를 기대)
    private String profileColor; // "#FFB84D"

    private String profileImageUrl;

    @Enumerated(EnumType.STRING)
    private Role role = Role.USER; // DB DEFAULT 'USER'

    private LocalDateTime termsAgreedAt; // 약관 동의 시점

    private boolean pushEventEnabled = true;
    private boolean pushPopularEnabled = true;
    private boolean pushReviewEnabled = true;

    private boolean withdrawn; // 탈퇴여부 (기본 false)
    private LocalDateTime withdrawnAt; // 탈퇴 시점

    @JdbcTypeCode(SqlTypes.TINYINT) // DB 칸이 TINYINT라서 (LibraryHours.weekday와 같은 이유)
    private int failedLoginCount; // 연속으로 틀린 횟수 0~5

    private LocalDateTime lockedUntil; // 이 시각까지 이메일 로그인 잠금

    // ===== 로그인 잠금 규칙 (NFR-08) =====
    public static final int MAX_LOGIN_FAILS = 5;
    public static final Duration LOCK_TIME = Duration.ofMinutes(5);

    /* 이메일 가입 (API-AUTH-04). 검사는 SignupService가 끝낸 뒤에 부름 */
    public static Member createLocal(String email, String encodedPassword, String nickname,
            Gender gender, AgeGroup ageGroup, boolean pushAgreed, LocalDateTime now) {
        Member m = new Member();
        m.provider = Provider.LOCAL;
        m.email = email;
        m.password = encodedPassword;
        m.nickname = nickname;
        m.gender = gender;
        m.ageGroup = ageGroup;
        m.termsAgreedAt = now;
        // 알림 동의(선택)를 안 했으면 알림 3개 다 끔 [제안]
        m.pushEventEnabled = pushAgreed;
        m.pushPopularEnabled = pushAgreed;
        m.pushReviewEnabled = pushAgreed;
        return m;
    }

    /*
     * 카카오 가입 (API-AUTH-03). 검사는 KakaoAuthService가 끝낸 뒤에 부름
     * email·password 없음. 카카오 사진이 있으면 프로필 = KAKAO, 없으면 기본 호롱이 [제안: API v2 AUTH-03]
     */
    public static Member createKakao(String kakaoId, String kakaoImageUrl, String nickname,
            Gender gender, AgeGroup ageGroup, boolean pushAgreed, LocalDateTime now) {
        Member m = new Member();
        m.provider = Provider.KAKAO;
        m.providerId = kakaoId;
        m.nickname = nickname;
        m.gender = gender;
        m.ageGroup = ageGroup;
        m.termsAgreedAt = now;
        if (kakaoImageUrl != null) {
            m.profileType = ProfileType.KAKAO;
            m.profileImageUrl = kakaoImageUrl;
        }
        m.pushEventEnabled = pushAgreed;
        m.pushPopularEnabled = pushAgreed;
        m.pushReviewEnabled = pushAgreed;
        return m;
    }

    /* 카카오 로그인할 때마다: 프로필이 KAKAO면 사진 주소를 최신으로 (내가 고른 호롱이·내 사진이면 안 건드림) */
    public void updateKakaoImage(String kakaoImageUrl) {
        if (profileType == ProfileType.KAKAO && kakaoImageUrl != null) {
            this.profileImageUrl = kakaoImageUrl;
        }
    }
    
    /*
     * 비밀번호 찾기로 새 비밀번호 저장 (API-AUTH-12)
     * 잠금도 같이 풀어 줌: 5번 틀려 잠긴 사람이 비밀번호를 찾으러 오는 경우가 많아서 (API v2 AUTH-12)
     */
    public void changePassword(String encodedPassword) {
        this.password = encodedPassword;
        resetLoginFailures();
    }

    /* 관리자가 역할 바꾸기 (API-ADM-23). 자기 자신 검사는 MemberAdminService가 먼저 함 */
    public void changeRole(Role role) {
        this.role = role;
    }

    // ===== [6.7] 내 정보 수정 (API-ME-02). 값 검사는 MeService가 끝낸 뒤에 부름 =====

    public void changeNickname(String nickname) {
        this.nickname = nickname;
    }

    public void changeGender(Gender gender) {
        this.gender = gender;
    }

    public void changeAgeGroup(AgeGroup ageGroup) {
        this.ageGroup = ageGroup;
    }

    /*
     * 프로필 종류 바꾸기 (HORONGI·NONE·KAKAO만. PHOTO는 사진 올리기 ME-04로만)
     * ERD 4-1: HORONGI·NONE이면 profile_image_url = NULL
     * KAKAO: 이미 KAKAO면 사진 주소 그대로, 다른 종류에서 KAKAO로 오면 주소가 없으니 NULL
     *        → 다음 카카오 로그인 때 updateKakaoImage가 채워 줘요. 그 전에는 화면이 호롱이로 보여요 [제안]
     */
    public void changeProfileType(ProfileType type) {
        if (type == ProfileType.KAKAO && this.profileType == ProfileType.KAKAO) {
            return;
        }
        this.profileType = type;
        this.profileImageUrl = null;
    }

    /* [6.7 사진] 내 사진으로 (API-ME-04). 주소 = ProfileImageStorage가 저장한 "/uploads/profile/…jpg" */
    public void changeToPhoto(String imageUrl) {
        this.profileType = ProfileType.PHOTO;
        this.profileImageUrl = imageUrl;
    }

    /* [6.7 사진] 내 사진 지우기 (API-ME-05): 호롱이로. 내 사진이 아니면(카카오 사진·호롱이) 그대로 [제안] */
    public void removePhoto() {
        if (this.profileType == ProfileType.PHOTO) {
            this.profileType = ProfileType.HORONGI;
            this.profileImageUrl = null;
        }
    }

    /* 지금 내 사진(PHOTO)의 주소. 아니면 null (파일을 지울지 볼 때) */
    public String photoUrl() {
        return this.profileType == ProfileType.PHOTO ? this.profileImageUrl : null;
    }

    public void changeProfileColor(String profileColor) {
        this.profileColor = profileColor;
    }

    /* 알림 켜기·끄기 (NOTI-03). null = 안 보낸 칸이라 그대로 */
    public void changePush(Boolean event, Boolean popular, Boolean review) {
        if (event != null) {
            this.pushEventEnabled = event;
        }
        if (popular != null) {
            this.pushPopularEnabled = popular;
        }
        if (review != null) {
            this.pushReviewEnabled = review;
        }
    }

    // ===== [6.7] 탈퇴 (API-ME-03, ERD v9 4-1 "탈퇴 처리" 1·2번) =====

    public static final String WITHDRAWN_NICKNAME_PREFIX = "탈퇴회원_";

    /*
     * 행은 지우지 않고 탈퇴 표시 + 개인정보 비우기. 남기는 것: provider·gender·age_group·role·created_at (11/4 확정)
     * 닉네임 = "탈퇴회원_" + 번호 → 닉네임 UQ에 안 걸리고, 같은 닉네임으로 남이 다시 가입할 수 있어요
     * (NicknameService가 "탈퇴회원_"으로 시작하는 닉네임은 막아 둬서 산 사람과 겹칠 일이 없어요)
     * 이메일·카카오 번호가 NULL이 돼서 같은 이메일·카카오로 새로 가입할 수 있어요 (새 회원 번호)
     */
    public void withdraw(LocalDateTime now) {
        this.withdrawn = true;
        this.withdrawnAt = now;
        this.email = null;
        this.password = null;
        this.providerId = null;
        this.profileImageUrl = null;      // 내 사진 파일은 MeService가 지워요 (가이드 ②)
        this.profileType = ProfileType.HORONGI;
        this.profileColor = null;
        this.nickname = WITHDRAWN_NICKNAME_PREFIX + id;
        resetLoginFailures();             // 잠금 칸도 비움 (탈퇴 회원은 어차피 로그인 못 함)
    }

    /* 지금 잠겨 있나 */
    public boolean isLocked(LocalDateTime now) {
        return lockedUntil != null && now.isBefore(lockedUntil);
    }

    /* 비밀번호 틀림 1번. 5번째면 5분 잠그고 횟수는 0으로 → true(방금 잠김) */
    public boolean recordLoginFailure(LocalDateTime now) {
        failedLoginCount++;
        if (failedLoginCount >= MAX_LOGIN_FAILS) {
            failedLoginCount = 0;
            lockedUntil = now.plus(LOCK_TIME);
            return true;
        }
        return false;
    }

    /* 로그인 성공: 틀린 기록 지우기 */
    public void resetLoginFailures() {
        failedLoginCount = 0;
        lockedUntil = null;
    }
}