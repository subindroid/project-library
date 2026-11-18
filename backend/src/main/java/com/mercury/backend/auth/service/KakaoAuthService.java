package com.mercury.backend.auth.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.auth.dto.KakaoSignupRequest;
import com.mercury.backend.external.kakao.KakaoProfile;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.member.domain.AgeGroup;
import com.mercury.backend.member.domain.Gender;
import com.mercury.backend.member.domain.Member;
import com.mercury.backend.member.service.MemberService;
import com.mercury.backend.member.service.NicknameService;

import lombok.RequiredArgsConstructor;

/*
 * 카카오 로그인(API-AUTH-02 콜백의 회원 찾기) + 카카오 가입 마무리(API-AUTH-03)
 * 이름은 패키지 개편안 1104 / 작업 순서 가이드 5장의 KakaoAuthService
 * 카카오와 직접 이야기하는 건 external/kakao, 세션 로그인은 SessionLoginService가 함
 */
@Service
@RequiredArgsConstructor
public class KakaoAuthService {

    private final MemberService memberService;
    private final NicknameService nicknameService;
    private final Clock clock;

    /*
     * 콜백에서 카카오 정보를 받은 뒤: 이미 가입한 카카오 회원인가?
     * 있음 → 프로필이 KAKAO면 사진 주소를 최신으로 바꾸고 회원을 돌려줌 (API v2 5장)
     * 없음 → 빈 값 (컨트롤러가 가입 대기를 세션에 적고 S7로 보냄)
     * 탈퇴한 카카오 회원은 provider_id가 비어 있어서 "없음" → 새로 가입 (API v2 5장)
     */
    @Transactional
    public Optional<Member> findMember(KakaoProfile profile) {
        Optional<Member> member = memberService.findActiveByKakaoId(profile.kakaoId());
        member.ifPresent(m -> m.updateKakaoImage(profile.profileImageUrl())); // 바뀐 값은 트랜잭션 끝날 때 UPDATE
        return member;
    }

    /*
     * API-AUTH-03 카카오 가입 마무리
     * 검사 순서: 1. 가입 대기 있나 2. 닉네임 3. 성별·연령대 4. 필수 약관 (AUTH-04와 같은 순서에서 이메일·비밀번호만 빠짐)
     * pending: 콜백 때 세션에 적어 둔 카카오 정보 (KakaoSession). 없으면 null
     */
    @Transactional
    public Member signup(KakaoSignupRequest request, KakaoSession.Pending pending) {
        // 1. 카카오 로그인을 안 거쳤거나, 이미 가입을 끝냈거나, 세션이 만료됨 → 403
        if (pending == null) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        // 가입 버튼을 두 번 눌렀거나 다른 탭에서 먼저 가입함 → 새로 만들지 않고 그 회원으로 [제안]
        Optional<Member> existing = memberService.findActiveByKakaoId(pending.kakaoId());
        if (existing.isPresent()) {
            return existing.get();
        }

        // 2. 닉네임 (모양·금칙어·중복). 카카오 닉네임을 그대로 쓰지 않고 S7에서 입력한 값으로
        String nickname = nicknameService.validate(request.nickname());

        // 3. ALL은 인기 순위 전용이라 가입 때는 못 고름
        if (request.gender() == Gender.ALL) {
            throw invalid("gender");
        }
        if (request.ageGroup() == AgeGroup.ALL) {
            throw invalid("ageGroup");
        }

        // 4. 필수 약관 3개
        if (!request.agreements().allRequiredAgreed()) {
            throw invalid("agreements");
        }

        LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
        return memberService.register(Member.createKakao(
                pending.kakaoId(),
                pending.profileImageUrl(),
                nickname,
                request.gender(),
                request.ageGroup(),
                request.agreements().push(),
                now));
    }

    private static BusinessException invalid(String field) {
        return new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", field));
    }
}