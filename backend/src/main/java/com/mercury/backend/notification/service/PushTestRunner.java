package com.mercury.backend.notification.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.mercury.backend.notification.dto.PushMessage;
import com.mercury.backend.notification.dto.PushSendResult;
import com.mercury.backend.notification.repository.PushSubscriptionRepository;

import lombok.extern.slf4j.Slf4j;

/*
 * [7.5] 개발용: 서버가 켜질 때 한 회원의 구독(기기)에 시험 알림 한 통 (MailTestRunner와 같은 방식)
 * app.push.test-member 값을 줄 때만 생김. 평소에는 없는 클래스처럼 동작. 기록(notification_log)은 안 남김
 *
 * 쓰는 법 (backend 폴더, 7번 회원에게):
 *   .\mvnw spring-boot:run "-Dspring-boot.run.arguments=--app.push.test-member=7"
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.push.test-member")
public class PushTestRunner implements ApplicationRunner {

    private final PushSender pushSender;
    private final PushSubscriptionRepository pushSubscriptionRepository;
    private final Long memberId;

    public PushTestRunner(PushSender pushSender, PushSubscriptionRepository pushSubscriptionRepository,
            @Value("${app.push.test-member}") Long memberId) {
        this.pushSender = pushSender;
        this.pushSubscriptionRepository = pushSubscriptionRepository;
        this.memberId = memberId;
    }

    @Override
    public void run(ApplicationArguments args) {
        var subscriptions = pushSubscriptionRepository.findByMemberIdOrderById(memberId);
        if (subscriptions.isEmpty()) {
            log.warn("시험 알림: {}번 회원 구독이 없어요. 브라우저에서 먼저 구독하세요 (PUSH-02)", memberId);
            return;
        }
        PushSendResult r = pushSender.send(subscriptions,
                new PushMessage("[서로] 알림 시험", "이 알림이 보이면 푸시 설정이 끝난 거예요.", "/me/notifications", "test"));
        log.info("시험 알림 끝: 구독 {}개 → 받음 {} / 실패 {} (그중 끝난 구독 지움 {})",
                r.target(), r.success(), r.fail(), r.gone());
    }
}
