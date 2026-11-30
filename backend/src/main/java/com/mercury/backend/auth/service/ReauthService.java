package com.mercury.backend.auth.service;

import java.util.Map;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.member.domain.Member;
import com.mercury.backend.member.domain.Provider;
import com.mercury.backend.member.service.MemberService;

import lombok.RequiredArgsConstructor;

/*
 * [6.7] 본인 확인 (API-AUTH-09)
 * 여기서는 "맞는 사람인가"만 판단하고, 세션에 적는 건 컨트롤러가 ReauthSession으로 해요
 * (가입·로그인에서 EmailAuthService가 판단만 하고 SessionLoginService가 세션을 만지는 것과 같은 나눔)
 * 회원은 MemberService로만 찾아요 (auth가 member의 repository를 직접 안 씀, 패키지 개편안 2장)
 */
@Service
@RequiredArgsConstructor
public class ReauthService {

    private final MemberService memberService;
    private final PasswordEncoder passwordEncoder;

    /*
     * 이메일 회원: 비밀번호가 맞나
     * - 비로그인 → 401 LOGIN_REQUIRED
     * - 카카오 회원이 이걸 부름 → 400 INVALID_INPUT {field: provider} (카카오는 카카오 로그인으로 확인)
     * - 비밀번호 틀림 → 400 PASSWORD_MISMATCH "비밀번호가 맞지 않아요." (11/9 결정 로그, #15)
     *   401이 아닌 이유: 이미 로그인한 사람이라 화면의 401 처리(로그인 팝업)에 걸리면 안 돼서
     *   로그인 잠금 횟수에는 안 넣어요 [제안: API v2 AUTH-09]
     */
    public void checkPassword(Long memberId, String rawPassword) {
        Member member = activeMember(memberId);
        if (member.getProvider() != Provider.LOCAL) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", "provider"));
        }
        // matches(입력한 글자, DB의 해시): 입력을 같은 방식으로 해시해서 비교해 줌 (해시를 풀지는 않음)
        if (!passwordEncoder.matches(rawPassword, member.getPassword())) {
            throw new BusinessException(ErrorCode.PASSWORD_MISMATCH);
        }
    }

    /*
     * 카카오 회원: 방금 카카오에서 받은 회원번호가 지금 로그인한 회원의 카카오 번호와 같나
     * 비로그인·탈퇴·이메일 회원·다른 카카오 계정이면 false (콜백은 JSON이 아니라 이동이라 오류 대신 true/false)
     */
    public boolean isSameKakao(Long memberId, String kakaoId) {
        if (memberId == null || kakaoId == null) {
            return false;
        }
        return memberService.findActive(memberId)
                .filter(m -> m.getProvider() == Provider.KAKAO)
                .map(m -> kakaoId.equals(m.getProviderId()))
                .orElse(false);
    }

    private Member activeMember(Long memberId) {
        if (memberId == null) {
            throw new BusinessException(ErrorCode.LOGIN_REQUIRED);
        }
        // 세션은 남아 있는데 회원이 탈퇴(다른 기기)한 경우도 비로그인처럼
        return memberService.findActive(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.LOGIN_REQUIRED));
    }
}