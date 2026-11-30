package com.mercury.backend.notification.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.notification.repository.PushSubscriptionRepository;

import lombok.RequiredArgsConstructor;

/*
 * 웹 푸시 구독 (push_subscription, ERD v9 4-16)
 * [6.7] 탈퇴 때 "그 회원 구독 지우기" (MeService가 부름)
 * [7.5] 엔티티·저장소가 생겨서 SQL 한 줄(JdbcOperations) 대신 저장소를 써요. 부르는 쪽(MeService)은 그대로
 */
@Service
@RequiredArgsConstructor
public class PushSubscriptionService {

    private final PushSubscriptionRepository pushSubscriptionRepository;

    /* 이 회원의 구독 전부 지우기. 지운 줄 수를 돌려줌 (없으면 0) */
    @Transactional
    public int deleteAllOf(Long memberId) {
        return pushSubscriptionRepository.deleteAllByMemberId(memberId);
    }
}
