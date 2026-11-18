package com.mercury.backend.member.service;

import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.member.domain.Member;
import com.mercury.backend.member.domain.Role;
import com.mercury.backend.member.repository.MemberRepository;

import lombok.RequiredArgsConstructor;

/*
 * 관리자 화면의 회원 관리 (API-ADM-19 목록, API-ADM-23 역할 바꾸기)
 * member 테이블은 member 패키지만 만짐 → admin 컨트롤러는 이 서비스를 부름 (패키지 개편안 1104 2장)
 * MemberService(다른 패키지용 창구, 오류 안 던짐)와 달리 여기는 판단까지 해서 오류를 던짐
 */
@Service
@RequiredArgsConstructor
public class MemberAdminService {

    static final int MAX_SIZE = 100;   // 한 번에 최대 100명 (도서관 목록과 같은 규칙)

    private final MemberRepository memberRepository;

    /* API-ADM-19 회원 목록·검색. keyword = 닉네임·이메일 일부, role = USER/ADMIN (둘 다 없어도 됨) */
    @Transactional(readOnly = true)
    public Page<Member> search(String keyword, Role role, int page, int size) {
        if (page < 0) {
            throw invalid("page");
        }
        if (size < 1 || size > MAX_SIZE) {
            throw invalid("size");
        }
        String trimmed = (keyword == null || keyword.isBlank()) ? null : keyword.trim();   // 빈 칸이면 조건 없음
        if (trimmed != null && trimmed.length() > 50) {
            throw invalid("keyword");
        }
        return memberRepository.searchActive(trimmed, role, PageRequest.of(page, size));
    }

    /*
     * API-ADM-23 역할 바꾸기 (USER ↔ ADMIN)
     *  - 없는 회원·탈퇴 회원 → 404
     *  - 관리자가 자기 자신을 USER로 → 409 SELF_ROLE_CHANGE (관리자가 0명이 되는 것 막기)
     * 주의: 바뀐 역할은 그 회원이 **다시 로그인해야** 적용됨 (역할은 로그인할 때 세션에 적히니까)
     */
    @Transactional
    public Member changeRole(Long targetId, Role newRole, Long myId) {
        Member target = memberRepository.findById(targetId)
                .filter(m -> !m.isWithdrawn())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        if (target.getId().equals(myId) && newRole != Role.ADMIN) {
            throw new BusinessException(ErrorCode.SELF_ROLE_CHANGE);
        }
        target.changeRole(newRole);   // 바뀐 값은 트랜잭션 끝날 때 UPDATE
        return target;
    }

    private static BusinessException invalid(String field) {
        return new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", field));
    }
}