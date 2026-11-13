package com.mercury.backend.auth.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.auth.dto.CheckResult.Result;
import com.mercury.backend.member.service.MemberService;

import lombok.RequiredArgsConstructor;

/* API-AUTH-07 이메일 중복 확인. 탈퇴 회원은 이메일이 지워져(null) 있어서 자연스럽게 AVAILABLE */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EmailCheckService {

    private final MemberService memberService;

    public Result check(String rawEmail) {
        String email = EmailRules.normalize(rawEmail);
        if (!EmailRules.isValid(email)) {
            return Result.INVALID;
        }
        return memberService.existsByEmail(email) ? Result.DUPLICATE : Result.AVAILABLE;
    }
}