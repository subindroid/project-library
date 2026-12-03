package com.mercury.backend.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.mercury.backend.external.webpush.WebPushResult;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.notification.domain.Notice;
import com.mercury.backend.notification.domain.NotificationLog;
import com.mercury.backend.notification.domain.NotificationType;
import com.mercury.backend.notification.domain.PushSubscription;
import com.mercury.backend.notification.dto.PushMessage;
import com.mercury.backend.notification.repository.NoticeRepository;
import com.mercury.backend.notification.repository.NotificationLogRepository;
import com.mercury.backend.notification.repository.PushSubscriptionRepository;

import tools.jackson.databind.json.JsonMapper;

/*
 * [8.3] 2단계: ADM-16 공지 전체 푸시
 * 7.5 PopularPushServiceTest와 같은 방식: 진짜 서비스 + 가짜는 인터페이스만(저장소 3개 + WebPushClient FakeClient)
 */
class NoticePushServiceTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final NoticeRepository noticeRepository = mock(NoticeRepository.class);
    private final PushSubscriptionRepository pushRepository = mock(PushSubscriptionRepository.class);
    private final NotificationLogRepository logRepository = mock(NotificationLogRepository.class);
    private final PushSenderTest.FakeClient client =
            new PushSenderTest.FakeClient(Map.of("https://e/102", WebPushResult.GONE));   // 102번 구독은 끝난 구독

    private NoticePushService serviceAt(LocalDateTime now) {
        Clock clock = Clock.fixed(ZonedDateTime.of(now, SEOUL).toInstant(), SEOUL);
        return new NoticePushService(
                new NoticeService(noticeRepository),
                new PushSender(client, pushRepository, JsonMapper.builder().build(), clock),
                new NotificationLogService(logRepository, clock),
                clock);
    }

    private static final LocalDateTime DAY = LocalDateTime.of(2026, 12, 3, 14, 0);

    private static Notice notice(long id, boolean visible, String content) {
        Notice n = Notice.create("서버 점검 안내", content, visible, 1L);
        ReflectionTestUtils.setField(n, "id", id);
        return n;
    }

    private static PushSubscription sub(long id) {
        PushSubscription s = PushSubscription.create(id, "https://e/" + id, "p", "a", null, DAY.minusDays(1));
        ReflectionTestUtils.setField(s, "id", id);
        return s;
    }

    private void claimOk(String refKey) {
        when(logRepository.existsByNotificationTypeAndRefKey(NotificationType.NOTICE, refKey)).thenReturn(false);
        when(logRepository.saveAndFlush(any())).thenAnswer(inv -> {
            NotificationLog log = inv.getArgument(0);
            ReflectionTestUtils.setField(log, "id", 41L);
            when(logRepository.findById(41L)).thenReturn(Optional.of(log));
            return log;
        });
    }

    @Test
    void 구독_전부에_보내고_오늘_기록_한_줄을_돌려준다() {
        when(noticeRepository.findById(12L)).thenReturn(Optional.of(notice(12, true, "6일 새벽 2시~4시\n점검해요.")));
        when(pushRepository.findAllByOrderByIdAsc()).thenReturn(List.of(sub(100), sub(101), sub(102)));
        claimOk("2026-12-03");

        NotificationLog log = serviceAt(DAY).push(12L, 7L);

        assertThat(log.getNotificationType()).isEqualTo(NotificationType.NOTICE);
        assertThat(log.getRefKey()).isEqualTo("2026-12-03");          // 하루 1회 = 날짜가 키
        assertThat(log.getNoticeId()).isEqualTo(12L);
        assertThat(log.getSentBy()).isEqualTo(7L);
        assertThat(log.getTargetCount()).isEqualTo(3);
        assertThat(log.getSuccessCount()).isEqualTo(2);
        assertThat(log.getFailCount()).isEqualTo(1);                    // 끝난 구독(GONE)은 실패로 셈
        assertThat(client.payloads.get(0)).contains("\"title\":\"[공지] 서버 점검 안내\"")
                .contains("\"body\":\"6일 새벽 2시~4시 점검해요.\"")     // 줄바꿈 → 띄어쓰기
                .contains("\"url\":\"/notices?open=12\"")
                .contains("\"tag\":\"notice-12\"");
        verify(pushRepository).deleteByIds(List.of(102L));             // 끝난 구독은 7.5 발송기가 지움
    }

    @Test
    void 오늘_이미_보냈으면_409_그리고_안_보냄() {
        when(noticeRepository.findById(12L)).thenReturn(Optional.of(notice(12, true, "본문")));
        when(logRepository.existsByNotificationTypeAndRefKey(NotificationType.NOTICE, "2026-12-03")).thenReturn(true);

        assertCode(() -> serviceAt(DAY).push(12L, 7L), ErrorCode.NOTICE_PUSH_ALREADY_SENT);
        assertThat(client.payloads).isEmpty();
    }

    @Test
    void 밤_9시_이후면_409_기록도_안_남김() {
        when(noticeRepository.findById(12L)).thenReturn(Optional.of(notice(12, true, "본문")));

        assertCode(() -> serviceAt(DAY.withHour(21)).push(12L, 7L), ErrorCode.PUSH_QUIET_HOURS);
        assertCode(() -> serviceAt(DAY.withHour(8)).push(12L, 7L), ErrorCode.PUSH_QUIET_HOURS);
        verify(logRepository, never()).saveAndFlush(any());
    }

    @Test
    void VAPID_키가_없으면_503_오늘_자리도_안_잡음() {
        when(noticeRepository.findById(12L)).thenReturn(Optional.of(notice(12, true, "본문")));
        client.enabled = false;

        assertCode(() -> serviceAt(DAY).push(12L, 7L), ErrorCode.PUSH_UNAVAILABLE);
        verify(logRepository, never()).saveAndFlush(any());             // 키를 넣고 오늘 다시 보낼 수 있게
    }

    @Test
    void 숨긴_공지는_400_없는_공지는_404() {
        when(noticeRepository.findById(12L)).thenReturn(Optional.of(notice(12, false, "본문")));
        when(noticeRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> serviceAt(DAY).push(12L, 7L)).isInstanceOfSatisfying(BusinessException.class, e -> {
            assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_INPUT);
            assertThat(e.getDetail()).isEqualTo(Map.of("field", "visible"));
        });
        assertCode(() -> serviceAt(DAY).push(99L, 7L), ErrorCode.NOTICE_NOT_FOUND);
    }

    @Test
    void 알림_내용은_본문_앞_80자() {
        PushMessage m = NoticePushService.message(notice(5, true, "가".repeat(100)));
        assertThat(m.body()).isEqualTo("가".repeat(80) + "…");
        assertThat(NoticePushService.message(notice(5, true, "짧은 글")).body()).isEqualTo("짧은 글");
    }

    private static void assertCode(Runnable call, ErrorCode code) {
        assertThatThrownBy(call::run).isInstanceOfSatisfying(BusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }
}
