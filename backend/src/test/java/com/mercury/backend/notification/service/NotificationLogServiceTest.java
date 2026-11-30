package com.mercury.backend.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

import com.mercury.backend.notification.domain.NotificationLog;
import com.mercury.backend.notification.domain.NotificationType;
import com.mercury.backend.notification.dto.PushSendResult;
import com.mercury.backend.notification.repository.NotificationLogRepository;

/* [7.5] 3단계: 보낸 기록. 한 번만(claim) / 그 날 줄에 더하기(addDaily) */
class NotificationLogServiceTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 5, 3, 40);

    private final NotificationLogRepository repository = mock(NotificationLogRepository.class);
    private final Clock clock = Clock.fixed(ZonedDateTime.of(NOW, SEOUL).toInstant(), SEOUL);
    private final NotificationLogService service = new NotificationLogService(repository, clock);

    @Test
    void 이번_달_줄이_없으면_자리를_잡고_번호를_준다() {
        when(repository.existsByNotificationTypeAndRefKey(NotificationType.POPULAR_MONTHLY, "2026-12")).thenReturn(false);
        when(repository.saveAndFlush(any())).thenAnswer(inv -> {
            NotificationLog log = inv.getArgument(0);
            ReflectionTestUtils.setField(log, "id", 11L);
            return log;
        });

        Optional<Long> id = service.claim(NotificationType.POPULAR_MONTHLY, "2026-12", "제목", "내용", null, null);

        assertThat(id).contains(11L);
    }

    @Test
    void 이미_보낸_달이면_빈_값이고_저장도_안_함() {
        when(repository.existsByNotificationTypeAndRefKey(NotificationType.POPULAR_MONTHLY, "2026-12")).thenReturn(true);

        assertThat(service.claim(NotificationType.POPULAR_MONTHLY, "2026-12", "제목", null, null, null)).isEmpty();
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void 거의_동시에_두_번이면_늦은_쪽은_UQ에_걸려_빈_값() {
        when(repository.existsByNotificationTypeAndRefKey(any(), any())).thenReturn(false);
        when(repository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("uq_notification_log_type_ref"));

        assertThat(service.claim(NotificationType.NOTICE, "2026-12-05", "공지", null, 3L, 1L)).isEmpty();
    }

    @Test
    void 보낸_뒤_숫자를_채운다() {
        NotificationLog log = NotificationLog.start(NotificationType.POPULAR_MONTHLY, "2026-12", "제목", null, null, null, NOW);
        when(repository.findById(11L)).thenReturn(Optional.of(log));

        service.finish(11L, new PushSendResult(5, 4, 1, 1));

        assertThat(log.getTargetCount()).isEqualTo(5);
        assertThat(log.getSuccessCount()).isEqualTo(4);
        assertThat(log.getFailCount()).isEqualTo(1);
    }

    @Test
    void 그_날_줄이_있으면_더하고_없으면_새로_만든다() {
        NotificationLog today = NotificationLog.start(NotificationType.EVENT_NEW, "2026-12-05", "제목", null, null, null, NOW);
        today.add(2, 2, 0);
        when(repository.findByNotificationTypeAndRefKey(NotificationType.EVENT_NEW, "2026-12-05")).thenReturn(Optional.of(today));

        service.addDaily(NotificationType.EVENT_NEW, "2026-12-05", "제목", null, new PushSendResult(3, 1, 2, 0));

        assertThat(today.getTargetCount()).isEqualTo(5);
        assertThat(today.getFailCount()).isEqualTo(2);
        verify(repository, never()).save(any());

        when(repository.findByNotificationTypeAndRefKey(NotificationType.EVENT_NEW, "2026-12-06")).thenReturn(Optional.empty());
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        service.addDaily(NotificationType.EVENT_NEW, "2026-12-06", "제목", null, new PushSendResult(1, 1, 0, 0));
        verify(repository).save(any());
    }
}
