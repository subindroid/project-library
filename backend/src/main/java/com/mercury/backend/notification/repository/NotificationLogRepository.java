package com.mercury.backend.notification.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mercury.backend.notification.domain.NotificationLog;
import com.mercury.backend.notification.domain.NotificationType;

public interface NotificationLogRepository extends JpaRepository<NotificationLog, Long> {

    // 이 종류를 이 날(이 달)에 이미 보냈나 (UQ가 막는 그 한 줄)
    Optional<NotificationLog> findByNotificationTypeAndRefKey(NotificationType type, String refKey);

    boolean existsByNotificationTypeAndRefKey(NotificationType type, String refKey);
}
