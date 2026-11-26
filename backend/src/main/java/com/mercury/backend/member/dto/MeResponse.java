package com.mercury.backend.member.dto;

import com.mercury.backend.member.domain.AgeGroup;
import com.mercury.backend.member.domain.Gender;
import com.mercury.backend.member.domain.Member;
import com.mercury.backend.member.domain.ProfileType;
import com.mercury.backend.member.domain.Provider;
import com.mercury.backend.member.domain.Role;

/*
 * API-ME-01 내 정보 모양. 가입(AUTH-04)·로그인(AUTH-05) 응답도 이 모양
 * 비밀번호·잠금 정보는 절대 안 넣음
 */
public record MeResponse(
        Long id,
        String nickname,
        Provider provider,
        String email,           // 카카오 회원은 null
        Gender gender,
        AgeGroup ageGroup,
        Role role,
        Profile profile,
        Push push,
        Library library) {

    public record Profile(ProfileType type, String color, String imageUrl) {
    }

    public record Push(boolean eventEnabled, boolean popularEnabled, boolean reviewEnabled) {
    }

    /*
     * 내 서재 요약 { readingCount: 읽은 책 수, ratingAverage: 내 평균 별점(없으면 null) }
     * [6.6] GET /api/me 는 MeController가 실제 값으로 채워요(withLibrary). 가입·로그인 응답은 지금처럼 0권·null
     */
    public record Library(long readingCount, Double ratingAverage) {

        public static final Library EMPTY = new Library(0, null);
    }

    /* [6.6] 내 서재 요약만 바꾼 복사본 (record는 값을 못 바꿔서 새로 만들어요) */
    public MeResponse withLibrary(Library library) {
        return new MeResponse(id, nickname, provider, email, gender, ageGroup, role, profile, push, library);
    }

    public static MeResponse from(Member m) {
        return new MeResponse(
                m.getId(),
                m.getNickname(),
                m.getProvider(),
                m.getEmail(),
                m.getGender(),
                m.getAgeGroup(),
                m.getRole(),
                new Profile(m.getProfileType(), m.getProfileColor(), m.getProfileImageUrl()),
                new Push(m.isPushEventEnabled(), m.isPushPopularEnabled(), m.isPushReviewEnabled()),
                Library.EMPTY);          // [6.6] /api/me 는 MeController가 withLibrary로 실제 값을 넣어요
    }
}