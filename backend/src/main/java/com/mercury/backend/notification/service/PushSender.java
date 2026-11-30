package com.mercury.backend.notification.service;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import com.mercury.backend.external.webpush.WebPushClient;
import com.mercury.backend.external.webpush.WebPushResult;
import com.mercury.backend.external.webpush.WebPushTarget;
import com.mercury.backend.notification.domain.PushSubscription;
import com.mercury.backend.notification.dto.PushMessage;
import com.mercury.backend.notification.dto.PushSendResult;
import com.mercury.backend.notification.repository.PushSubscriptionRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.json.JsonMapper;

/*
 * [7.5] 발송기: "이 구독들에 이 알림 보내기" 하나만 하는 곳 (누구에게 보낼지는 부르는 쪽이 정함)
 *   NOTI-01 새 행사(EventPushService), NOTI-02 인기 도서(PopularPushService),
 *   8.3 ADM-16 공지 전체 푸시도 이걸 그대로 씀: sendToAll(message)
 *
 * 하는 일
 *   ① 알림 내용을 JSON 바이트로 (한 번만)
 *   ② 구독마다 WebPushClient.send (한 구독이 실패해도 다음 구독은 계속)
 *   ③ 404·410 구독은 지우고, 받은 구독은 last_success_at = 지금
 *   ④ 합계(PushSendResult) 돌려줌 → 부르는 쪽이 notification_log에 적음
 * 트랜잭션 없음: 수십 번 HTTP를 보내는 동안 DB 연결을 붙잡지 않게. ③만 저장소가 짧게 트랜잭션
 * 한 번에 하나씩 보냄 (회원 수가 적어서 충분. 수천 명이 되면 여러 개를 동시에 보내도록 바꿔야 함 [제안])
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PushSender {

    static final int TTL_SECONDS = 24 * 60 * 60;   // 폰이 꺼져 있으면 하루까지 기다렸다 줌 (넘으면 버림) [제안]

    private final WebPushClient webPushClient;
    private final PushSubscriptionRepository pushSubscriptionRepository;
    private final JsonMapper jsonMapper;
    private final Clock clock;

    /* VAPID 키가 있나. 없으면 부르는 쪽이 보내기를 아예 건너뜀 (기록도 안 남김) */
    public boolean isEnabled() {
        return webPushClient.isEnabled();
    }

    /* [8.3 ADM-16 공지] 구독 전부에 (공지 알림은 끌 수 없음, NOTI-03 ②. 탈퇴하면 구독이 지워져서 탈퇴 회원은 없음) */
    public PushSendResult sendToAll(PushMessage message) {
        return send(pushSubscriptionRepository.findAllByOrderByIdAsc(), message);
    }

    public PushSendResult send(List<PushSubscription> subscriptions, PushMessage message) {
        if (subscriptions.isEmpty()) {
            return PushSendResult.EMPTY;
        }
        if (!webPushClient.isEnabled()) {
            log.warn("웹 푸시가 꺼져 있어서(VAPID 키 없음) {}개 구독에 안 보냄", subscriptions.size());
            return new PushSendResult(subscriptions.size(), 0, subscriptions.size(), 0);
        }
        byte[] payload = jsonMapper.writeValueAsString(message).getBytes(StandardCharsets.UTF_8);

        List<Long> sent = new ArrayList<>();
        List<Long> gone = new ArrayList<>();
        int failed = 0;
        for (PushSubscription s : subscriptions) {
            WebPushResult r = webPushClient.send(new WebPushTarget(s.getEndpoint(), s.getP256dh(), s.getAuth()),
                    payload, TTL_SECONDS);
            switch (r) {
                case SENT -> sent.add(s.getId());
                case GONE -> gone.add(s.getId());
                case FAILED -> failed++;
            }
        }
        if (!gone.isEmpty()) {
            pushSubscriptionRepository.deleteByIds(gone);   // 끝난 구독은 다시 보내지 않게 바로 지움 (ERD 4-16)
        }
        if (!sent.isEmpty()) {
            pushSubscriptionRepository.markSuccess(sent, LocalDateTime.now(clock));
        }
        return new PushSendResult(subscriptions.size(), sent.size(), failed + gone.size(), gone.size());
    }
}
