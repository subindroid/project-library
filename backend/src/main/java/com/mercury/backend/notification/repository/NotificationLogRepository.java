package com.mercury.backend.notification.repository;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mercury.backend.notification.domain.NotificationLog;
import com.mercury.backend.notification.domain.NotificationType;

public interface NotificationLogRepository extends JpaRepository<NotificationLog, Long> {

    // 이 종류를 이 날(이 달)에 이미 보냈나 (UQ가 막는 그 한 줄)
    Optional<NotificationLog> findByNotificationTypeAndRefKey(NotificationType type, String refKey);

    boolean existsByNotificationTypeAndRefKey(NotificationType type, String refKey);

    // [8.3] ADM-17 보낸 알림 기록: 최신순, 종류(type)가 null이면 전부
    @Query("""
            select l from NotificationLog l
            where (:type is null or l.notificationType = :type)
            order by l.createdAt desc, l.id desc
            """)
    Page<NotificationLog> adminSearch(@Param("type") NotificationType type, Pageable pageable);
}
