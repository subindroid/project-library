package com.mercury.backend.admin.dto;

import java.time.OffsetDateTime;

import com.mercury.backend.global.config.TimeConfig;
import com.mercury.backend.member.domain.Member;
import com.mercury.backend.member.domain.Provider;
import com.mercury.backend.member.domain.Role;

/*
 * 관리자 회원 목록 한 줄 (API-ADM-19, ADM-23 응답)
 * 비밀번호·잠금 정보 같은 건 안 보냄. email은 카카오 회원이면 null
 * [QA TC-ADM05-01] email은 일부 가려서 보냄 (REQ-ADM-05 보안: 예 ab***@naver.com)
 *   → 화면(AdminMemberPage)은 받은 값을 그대로 찍으니 프론트는 안 고쳐도 됨
 *   → 검색(keyword)은 DB의 원래 이메일로 하니 전체 주소로 검색해도 그대로 찾아짐
 */
public record AdminMemberResponse(
        Long id,
        String nickname,
        String email,
        Provider provider,
        Role role,
        OffsetDateTime createdAt) {

    private static final String MASK = "***";   // 가린 자리 (글자 수와 상관없이 항상 별 3개 → 길이도 안 드러남)

    public static AdminMemberResponse from(Member m) {
        return new AdminMemberResponse(
                m.getId(),
                m.getNickname(),
                maskEmail(m.getEmail()),          // 원문 대신 가린 값
                m.getProvider(),
                m.getRole(),
                m.getCreatedAt().atZone(TimeConfig.SEOUL).toOffsetDateTime());   // "2026-11-18T14:00:00+09:00"
    }

    /*
     * 이메일 일부 가리기 [제안: 규칙은 요구사항 예시 ab***@naver.com에 맞춤]
     *  - null(카카오 회원·탈퇴 회원) → null 그대로
     *  - @ 앞이 3글자 이상 → 앞 2글자만 보임   abcdef@naver.com → ab***@naver.com
     *  - @ 앞이 1~2글자   → 앞 1글자만 보임   ab@naver.com     → a***@naver.com (2글자 다 보이면 안 가린 것과 같아서)
     *  - @가 없거나 맨 앞  → 전부 가림 "***"  (가입 때 이메일 형식 검사를 하니 실제로는 안 나옴)
     *  - @ 뒤(도메인)는 그대로 보임
     */
    static String maskEmail(String email) {
        if (email == null) {
            return null;
        }
        int at = email.lastIndexOf('@');          // 마지막 @ 위치 (없으면 -1)
        if (at <= 0) {                            // -1(@ 없음) 또는 0(@ 앞이 빈칸)
            return MASK;
        }
        int keep = at >= 3 ? 2 : 1;               // at = @ 앞 글자 수
        return email.substring(0, keep) + MASK + email.substring(at);   // 앞 keep글자 + *** + "@도메인"
    }
}
