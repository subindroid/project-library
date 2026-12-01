package com.mercury.backend.member.service;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.member.domain.Member;
import com.mercury.backend.member.domain.Provider;
import com.mercury.backend.member.dto.PushProfile;
import com.mercury.backend.member.repository.MemberRepository;

import lombok.RequiredArgsConstructor;

/*
 * 다른 패키지(auth 등)가 회원을 찾거나 저장할 때 부르는 창구
 * 패키지 개편안 1104 2장: "남의 repository를 직접 쓰지 않고 그 패키지의 service를 불러서"
 * 여기 메서드는 오류를 던지지 않고 결과만 돌려줌 (판단은 부르는 쪽이)
 */
@Service
@RequiredArgsConstructor
public class MemberService {

    private final MemberRepository memberRepository;

    /* 이 이메일을 쓰는 회원이 있나 (탈퇴 회원·카카오 회원은 email이 null이라 안 잡힘) */
    @Transactional(readOnly = true)
    public boolean existsByEmail(String email) {
        return memberRepository.existsByEmail(email);
    }

    /* 탈퇴 안 한 회원을 이메일로 찾기 (이메일 로그인) */
    @Transactional(readOnly = true)
    public Optional<Member> findActiveByEmail(String email) {
        return memberRepository.findByEmail(email).filter(m -> !m.isWithdrawn());
    }

    /* 새 회원 저장 (가입) */
    @Transactional
    public Member register(Member member) {
        return memberRepository.save(member);
    }

    /* [6.7] 탈퇴 안 한 회원을 번호로 찾기 (본인 확인 AUTH-09) */
    @Transactional(readOnly = true)
    public Optional<Member> findActive(Long memberId) {
        return memberRepository.findById(memberId).filter(m -> !m.isWithdrawn());
    }

    /* 탈퇴 안 한 카카오 회원을 카카오 회원번호로 찾기 (카카오 로그인) */
    @Transactional(readOnly = true)
    public Optional<Member> findActiveByKakaoId(String kakaoId) {
        return memberRepository.findByProviderAndProviderId(Provider.KAKAO, kakaoId).filter(m -> !m.isWithdrawn());
    }

    /* [7.5] NOTI-01: 이 회원들 중 탈퇴 안 했고 행사 알림을 켠 회원 번호 */
    @Transactional(readOnly = true)
    public List<Long> findEventPushIds(Collection<Long> memberIds) {
        if (memberIds.isEmpty()) {
            return List.of();
        }
        return memberRepository.findEventPushIds(memberIds);
    }

    /* [7.5] NOTI-02: 탈퇴 안 했고 인기 도서 알림을 켠 회원의 번호·연령대·성별 */
    @Transactional(readOnly = true)
    public List<PushProfile> findPopularPushProfiles() {
        return memberRepository.findByWithdrawnFalseAndPushPopularEnabledTrue().stream()
                .map(m -> new PushProfile(m.getId(), m.getAgeGroup(), m.getGender()))
                .toList();
    }
}
