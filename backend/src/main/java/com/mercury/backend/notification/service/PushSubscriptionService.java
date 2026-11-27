package com.mercury.backend.notification.service;

import org.springframework.jdbc.core.JdbcOperations;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

/*
 * [6.7] 웹 푸시 구독 (push_subscription, ERD v9 4-16)
 * 지금은 탈퇴 때 "그 회원 구독 지우기" 하나만 있어요. 푸시 기능(알림 작업)을 만들 때 엔티티·저장소를 만들고
 * 이 메서드 안쪽만 저장소 호출로 바꾸면 돼요 (부르는 쪽 MeService는 그대로)
 *
 * 왜 JPA 대신 SQL 한 줄(JdbcOperations)?
 *   push_subscription 엔티티가 아직 없어서 JPA로는 이 표를 못 만져요. 엔티티를 지금 만들면 6.7 범위를 넘어서,
 *   스프링에 이미 들어 있는 JdbcTemplate으로 DELETE 한 줄만 보내요
 *   JdbcOperations = JdbcTemplate의 인터페이스 (테스트에서 가짜로 바꾸기 쉬움, 수빈 PC Mockito 규칙)
 * 왜 member 패키지가 아니라 여기? 푸시 구독은 알림(notification) 것이라, 남의 표를 member가 직접 안 만지게
 */
@Service
@RequiredArgsConstructor
public class PushSubscriptionService {

    private final JdbcOperations jdbc;

    /* 이 회원의 구독 전부 지우기. 지운 줄 수를 돌려줌 (없으면 0) */
    @Transactional
    public int deleteAllOf(Long memberId) {
        // ? 자리에 memberId가 들어가요 (글자를 이어 붙이지 않아서 SQL 주입 걱정 없음)
        return jdbc.update("DELETE FROM push_subscription WHERE member_id = ?", memberId);
    }
}
