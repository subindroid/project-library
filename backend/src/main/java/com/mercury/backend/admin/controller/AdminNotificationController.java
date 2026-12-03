package com.mercury.backend.admin.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.mercury.backend.admin.dto.AdminNotificationResponse;
import com.mercury.backend.global.common.ApiResponse;
import com.mercury.backend.global.common.PageResponse;
import com.mercury.backend.notification.domain.NotificationType;
import com.mercury.backend.notification.service.NotificationLogService;

import lombok.RequiredArgsConstructor;

/* [8.3] 관리자 보낸 알림 기록 A5 (API-ADM-17). 공지 푸시뿐 아니라 자동 알림(NOTI-01·02)도 다 나와요 */
@RestController
@RequiredArgsConstructor
public class AdminNotificationController {

    private final NotificationLogService notificationLogService;

    /* GET /api/admin/notifications?type=NOTICE&page=0&size=20 (type 없으면 전부, 없는 type이면 400) */
    @GetMapping("/api/admin/notifications")
    public ApiResponse<PageResponse<AdminNotificationResponse>> search(
            @RequestParam(required = false) NotificationType type,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(PageResponse.of(
                notificationLogService.search(type, page, size).map(AdminNotificationResponse::from)));
    }
}
