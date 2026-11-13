package com.mercury.backend.member.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mercury.backend.member.domain.Member;
import com.mercury.backend.member.domain.Provider;

public interface MemberRepository extends JpaRepository<Member, Long> {

    Optional<Member> findByEmail(String email);                                    // 이메일 로그인

    Optional<Member> findByProviderAndProviderId(Provider provider, String providerId);   // 카카오 로그인

    boolean existsByEmail(String email);                                           // 가입 때 이메일 중복

    boolean existsByNickname(String nickname);                                     // 닉네임 중복
}