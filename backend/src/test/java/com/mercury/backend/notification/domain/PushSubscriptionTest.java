package com.mercury.backend.notification.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

/* [7.5] 1단계: 구독·보낸 기록 엔티티의 작은 메서드들 (DB 없이) */
class PushSubscriptionTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 1, 9, 0);

    @Test
    void 처음_구독은_성공_기록이_없다() {
        PushSubscription s = PushSubscription.create(1L, "https://fcm.googleapis.com/fcm/send/abc", "키", "인증", "Chrome", NOW);

        assertThat(s.getMemberId()).isEqualTo(1L);
        assertThat(s.getCreatedAt()).isEqualTo(NOW);
        assertThat(s.getLastSuccessAt()).isNull();
    }

    @Test
    void 같은_기기에서_다른_회원이_구독하면_주인과_키가_바뀐다() {
        PushSubscription s = PushSubscription.create(1L, "https://fcm.googleapis.com/fcm/send/abc", "옛키", "옛인증", "Chrome", NOW);

        s.renew(2L, "새키", "새인증", "Edge", NOW.plusDays(1));

        assertThat(s.getMemberId()).isEqualTo(2L);
        assertThat(s.getP256dh()).isEqualTo("새키");
        assertThat(s.getAuth()).isEqualTo("새인증");
        assertThat(s.getUserAgent()).isEqualTo("Edge");
        assertThat(s.getEndpoint()).isEqualTo("https://fcm.googleapis.com/fcm/send/abc");   // 주소는 그대로
    }

    @Test
    void 보낸_결과는_같은_줄에_더해진다() {
        NotificationLog log = NotificationLog.start(NotificationType.EVENT_NEW, "2026-12-01", "제목", null, null, null, NOW);

        log.add(3, 2, 1);
        log.add(2, 2, 0);   // 같은 날 두 번째 발송

        assertThat(log.getTargetCount()).isEqualTo(5);
        assertThat(log.getSuccessCount()).isEqualTo(4);
        assertThat(log.getFailCount()).isEqualTo(1);
        assertThat(log.getSentBy()).isNull();   // 자동 발송
    }
}
