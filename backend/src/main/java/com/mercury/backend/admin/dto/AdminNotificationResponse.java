package com.mercury.backend.admin.dto;

import java.time.OffsetDateTime;

import com.mercury.backend.notification.domain.NotificationLog;
import com.mercury.backend.notification.domain.NotificationType;

/*
 * [8.3] 보낸 알림 한 줄 (API-ADM-17 목록, API-ADM-16 공지 푸시 응답)
 * 한 번 보내기(묶음) = 한 줄. 숫자 3개 = 보내려고 한 수 / 받음 / 실패 (끝난 구독은 실패에 포함, 7.5 PushSendResult)
 *   EVENT_NEW(NOTI-01)는 같은 날 여러 번 보내면 같은 줄에 더해져요 (7.5 addDaily)
 */
public record AdminNotificationResponse(
        Long id,
        NotificationType notificationType,   // EVENT_NEW / POPULAR_MONTHLY / NOTICE / REVIEW_REMIND
        String refKey,                       // "2026-12-03"(날) 또는 "2026-12"(달)
        String title,
        String body,
        Long noticeId,                       // 공지 푸시만. 공지를 지웠으면 null
        int targetCount,
        int successCount,
        int failCount,
        Long sentBy,                         // 보낸 관리자. 자동 알림은 null
        OffsetDateTime createdAt) {

    public static AdminNotificationResponse from(NotificationLog l) {
        return new AdminNotificationResponse(l.getId(), l.getNotificationType(), l.getRefKey(), l.getTitle(),
                l.getBody(), l.getNoticeId(), l.getTargetCount(), l.getSuccessCount(), l.getFailCount(),
                l.getSentBy(), AdminSyncLogResponse.seoul(l.getCreatedAt()));
    }
}
