package com.mercury.backend.admin.dto;

import java.time.OffsetDateTime;

import com.mercury.backend.global.config.TimeConfig;
import com.mercury.backend.member.domain.Member;
import com.mercury.backend.member.domain.Provider;
import com.mercury.backend.member.domain.Role;

/*
 * 관리자 회원 목록 한 줄 (API-ADM-19, ADM-23 응답)
 * 비밀번호·잠금 정보 같은 건 안 보냄. email은 카카오 회원이면 null
 */
public record AdminMemberResponse(
        Long id,
        String nickname,
        String email,
        Provider provider,
        Role role,
        OffsetDateTime createdAt) {

    public static AdminMemberResponse from(Member m) {
        return new AdminMemberResponse(
                m.getId(),
                m.getNickname(),
                m.getEmail(),
                m.getProvider(),
                m.getRole(),
                m.getCreatedAt().atZone(TimeConfig.SEOUL).toOffsetDateTime());   // "2026-11-18T14:00:00+09:00"
    }
}