package com.mercury.backend.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.notification.domain.NotificationType;
import com.mercury.backend.notification.repository.NotificationLogRepository;

/* [8.3] 2단계: ADM-17 보낸 알림 기록 읽기 (7.5 NotificationLogServiceTest는 안 건드리고 따로) */
class NotificationLogSearchTest {

    private final NotificationLogRepository repository = mock(NotificationLogRepository.class);
    private final NotificationLogService service = new NotificationLogService(repository, Clock.systemDefaultZone());

    @Test
    void 종류를_그대로_넘기고_쪽은_최대_100줄() {
        when(repository.adminSearch(any(), any())).thenReturn(Page.empty());
        service.search(NotificationType.NOTICE, 0, 20);
        verify(repository).adminSearch(eq(NotificationType.NOTICE), eq(PageRequest.of(0, 20)));
        service.search(null, 1, 100);
        verify(repository).adminSearch(eq(null), eq(PageRequest.of(1, 100)));

        assertThatThrownBy(() -> service.search(null, 0, 101)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.search(null, -1, 20)).isInstanceOf(BusinessException.class);
    }

    @Test
    void 없는_기록은_404() {
        when(repository.findById(5L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.get(5L)).isInstanceOfSatisfying(BusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND));
    }
}
