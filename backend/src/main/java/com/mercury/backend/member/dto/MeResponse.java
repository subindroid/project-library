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

    /* 내 서재 요약. reading_log 엔티티가 아직 없어서 지금은 0권·null (내 서재 작업 때 채움) */
    public record Library(int readingCount, Double ratingAverage) {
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
                new Library(0, null));   // TODO 내 서재(reading_log) 작업 때 실제 값
    }
}