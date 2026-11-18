package com.mercury.backend.member.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

/* 카카오 회원 만들기·사진 갱신 (API-AUTH-02·03) */
class MemberKakaoTest {

    private final LocalDateTime now = LocalDateTime.of(2026, 11, 18, 10, 0, 0);

    @Test
    void 카카오_사진이_있으면_프로필이_KAKAO() {
        Member m = Member.createKakao("123", "https://k.kakaocdn.net/p.jpg", "책읽는사람",
                Gender.FEMALE, AgeGroup.TWENTIES, true, now);

        assertThat(m.getProvider()).isEqualTo(Provider.KAKAO);
        assertThat(m.getProviderId()).isEqualTo("123");
        assertThat(m.getEmail()).isNull(); // 카카오 회원은 이메일·비밀번호 없음 (ERD 4-1)
        assertThat(m.getPassword()).isNull();
        assertThat(m.getProfileType()).isEqualTo(ProfileType.KAKAO);
        assertThat(m.getProfileImageUrl()).isEqualTo("https://k.kakaocdn.net/p.jpg");
        assertThat(m.getRole()).isEqualTo(Role.USER);
        assertThat(m.getTermsAgreedAt()).isEqualTo(now);
    }

    @Test
    void 카카오_사진이_없으면_기본_호롱이() {
        Member m = Member.createKakao("123", null, "책읽는사람", Gender.MALE, AgeGroup.THIRTIES, false, now);

        assertThat(m.getProfileType()).isEqualTo(ProfileType.HORONGI);
        assertThat(m.getProfileImageUrl()).isNull();
        assertThat(m.isPushEventEnabled()).isFalse(); // 알림 동의 안 함 → 3개 다 끔 (이메일 가입과 같음)
    }

    @Test
    void 로그인할_때_KAKAO_프로필이면_사진_주소를_바꾼다() {
        Member m = Member.createKakao("123", "https://old.jpg", "a", Gender.FEMALE, AgeGroup.TWENTIES, true, now);

        m.updateKakaoImage("https://new.jpg");
        assertThat(m.getProfileImageUrl()).isEqualTo("https://new.jpg");

        m.updateKakaoImage(null); // 이번엔 사진을 못 받음 → 옛 주소 그대로
        assertThat(m.getProfileImageUrl()).isEqualTo("https://new.jpg");
    }

    @Test
    void 호롱이_프로필이면_사진_주소를_안_건드린다() {
        Member m = Member.createKakao("123", null, "a", Gender.FEMALE, AgeGroup.TWENTIES, true, now);

        m.updateKakaoImage("https://new.jpg");
        assertThat(m.getProfileImageUrl()).isNull();
    }
}
