package com.mercury.backend.member.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.member.dto.MeResponse;
import com.mercury.backend.member.repository.MemberRepository;

import lombok.RequiredArgsConstructor;

/* API-ME-01 내 정보 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MeService {

    private final MemberRepository memberRepository;

    /* 비로그인(memberId null)·없는 회원·탈퇴 회원이면 null → 응답 data: null (11/4 확정: 401 아님) */
    public MeResponse getMe(Long memberId) {
        if (memberId == null) {
            return null;
        }
        return memberRepository.findById(memberId)
                .filter(m -> !m.isWithdrawn())
                .map(MeResponse::from)
                .orElse(null);
    }
}