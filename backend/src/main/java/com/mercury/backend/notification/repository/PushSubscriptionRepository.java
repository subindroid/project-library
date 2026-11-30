package com.mercury.backend.notification.repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.notification.domain.PushSubscription;

public interface PushSubscriptionRepository extends JpaRepository<PushSubscription, Long> {

    // 같은 기기(endpoint)로 이미 구독했나 (PUSH-02 다시 허용)
    Optional<PushSubscription> findByEndpoint(String endpoint);

    // 이 기기 구독 삭제 (PUSH-03). 내 것만 지움. 지운 줄 수 (없으면 0)
    @Modifying
    @Query("delete from PushSubscription s where s.memberId = :memberId and s.endpoint = :endpoint")
    int deleteMine(@Param("memberId") Long memberId, @Param("endpoint") String endpoint);

    // 탈퇴: 이 회원 구독 전부 (6.7에서 SQL 한 줄로 하던 것)
    @Modifying
    @Query("delete from PushSubscription s where s.memberId = :memberId")
    int deleteAllByMemberId(@Param("memberId") Long memberId);

    /*
     * [7.5] 발송 뒤 정리 2가지 (3단계 발송기 PushSender가 씀). 발송기는 트랜잭션 없이 돌아서(보내는 동안 DB 연결을 붙잡지 않게)
     * 이 두 메서드는 저장소에서 바로 @Transactional (고치는 쿼리는 트랜잭션 안에서만 돼요)
     */

    // 푸시 서버가 404·410(구독 끝남)을 주면 그 구독 지우기
    @Transactional
    @Modifying
    @Query("delete from PushSubscription s where s.id in :ids")
    int deleteByIds(@Param("ids") Collection<Long> ids);

    // 받았다(201)고 한 구독들의 마지막 성공 시각
    @Transactional
    @Modifying
    @Query("update PushSubscription s set s.lastSuccessAt = :now where s.id in :ids")
    int markSuccess(@Param("ids") Collection<Long> ids, @Param("now") LocalDateTime now);

    /*
     * 보낼 대상 찾기. 누구에게 보낼지(탈퇴 안 함·알림 켬)는 member 패키지(MemberService)가 회원 번호로 골라 주고,
     * 여기서는 그 번호들의 구독만 꺼내요 (남의 표는 그 패키지 service로, 패키지 개편안 1104 2장)
     */

    // [NOTI-01·02] 이 회원들의 구독 전부
    List<PushSubscription> findByMemberIdIn(Collection<Long> memberIds);

    // [8.3 ADM-16 공지 전체 푸시] 구독 전부 (탈퇴하면 구독이 바로 지워져서 남은 구독 = 탈퇴 안 한 회원 것)
    List<PushSubscription> findAllByOrderByIdAsc();

    // [시험 발송] 한 회원의 구독
    List<PushSubscription> findByMemberIdOrderById(Long memberId);
}
