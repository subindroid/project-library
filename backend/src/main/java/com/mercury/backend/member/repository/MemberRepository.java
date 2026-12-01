package com.mercury.backend.member.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mercury.backend.member.domain.Role;
import com.mercury.backend.member.domain.Member;
import com.mercury.backend.member.domain.Provider;

public interface MemberRepository extends JpaRepository<Member, Long> {

    Optional<Member> findByEmail(String email);                                    // 이메일 로그인

    Optional<Member> findByProviderAndProviderId(Provider provider, String providerId);   // 카카오 로그인

    boolean existsByEmail(String email);                                           // 가입 때 이메일 중복

    boolean existsByNickname(String nickname);                                     // 닉네임 중복

    /*
     * 관리자 회원 목록 (API-ADM-19): 탈퇴 안 한 회원 중 닉네임·이메일에 keyword가 들어간 사람, 역할로 거르기
     * keyword·role이 null이면 그 조건은 안 씀. 최근 가입 순
     * JPQL = 테이블 대신 엔티티(Member) 이름으로 쓰는 SQL. :keyword 자리에 메서드 값이 들어감
     */
    @Query("""
            select m from Member m
            where m.withdrawn = false
              and (:role is null or m.role = :role)
              and (:keyword is null
                   or m.nickname like concat('%', :keyword, '%')
                   or m.email like concat('%', :keyword, '%'))
            order by m.id desc
            """)
    Page<Member> searchActive(@Param("keyword") String keyword, @Param("role") Role role, Pageable pageable);

    // [7.5] NOTI-01: 이 회원들 중 탈퇴 안 했고 행사 알림을 켠 사람
    @Query("select m.id from Member m where m.id in :ids and m.withdrawn = false and m.pushEventEnabled = true")
    List<Long> findEventPushIds(@Param("ids") Collection<Long> ids);

    // [7.5] NOTI-02: 탈퇴 안 했고 인기 도서 알림을 켠 회원 전부
    List<Member> findByWithdrawnFalseAndPushPopularEnabledTrue();
}
