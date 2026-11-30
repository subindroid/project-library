package com.mercury.backend.notification.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.notification.domain.NotificationLog;
import com.mercury.backend.notification.domain.NotificationType;
import com.mercury.backend.notification.dto.PushSendResult;
import com.mercury.backend.notification.repository.NotificationLogRepository;

import lombok.RequiredArgsConstructor;

/*
 * [7.5] 보낸 알림 기록 (notification_log, ERD 4-17). 쓰는 법 두 가지. 
 *
 * ① "한 번만" 알림 (NOTI-02 월 1회, 8.3 ADM-16 공지 하루 1회)
 *      claim() 먼저 -> 줄이 생기면 보내기 -> finish()로 숫자 채우기
 *      이미 그 달(그 날) 줄이 있으면 claim()이 빈 값 -> 안 보냄
 *      보내기 "전에" 줄을 넣는 이유: 두 번 눌러도, 수집을 두 번 돌려도 DB UQ가 두 번째를 막아서
 * ② "여러 번 더하는" 알림 (NOTI-01 새 행사: 관리자가 같은 날 행사 수집을 또 돌리면 새 행사가 또 생길 수 있음)
 *      다 보낸 뒤 addDaily() -> 그 날 줄이 있으면 숫자를 더하고, 없으면 새로
 */
@Service
@RequiredArgsConstructor
public class NotificationLogService {

    private final NotificationLogRepository notificationLogRepository;
    private final Clock clock;

    /*
     * ① 자리 잡기. 새 줄 번호를 돌려줌, 이미 있으면 빈 값
     * @Transactional을 일부러 안 붙임: saveAndFlush가 자기 트랜잭션에서 바로 INSERT → UQ에 걸리면 여기서 예외를 잡음
     *   (바깥에 트랜잭션이 있으면 예외 뒤 그 트랜잭션 전체가 "실패"로 찍혀 버림)
     */
    public Optional<Long> claim(NotificationType type, String refKey, String title, String body,
            Long noticeId, Long sentBy) {
        if (notificationLogRepository.existsByNotificationTypeAndRefKey(type, refKey)) {
            return Optional.empty();
        }
        try {
            NotificationLog log = notificationLogRepository.saveAndFlush(
                    NotificationLog.start(type, refKey, title, body, noticeId, sentBy, LocalDateTime.now(clock)));
            return Optional.of(log.getId());
        } catch (DataIntegrityViolationException e) {
            return Optional.empty();       // 거의 동시에 두 번 → 늦은 쪽이 UQ에 걸림
        }
    }

    /* ① 보낸 뒤 숫자 채우기 */
    @Transactional
    public void finish(Long logId, PushSendResult result) {
        notificationLogRepository.findById(logId)
                .ifPresent(log -> log.add(result.target(), result.success(), result.fail()));
    }

    /* ② 그 날 줄에 더하기 (없으면 새로) */
    @Transactional
    public void addDaily(NotificationType type, String refKey, String title, String body, PushSendResult result) {
        NotificationLog log = notificationLogRepository.findByNotificationTypeAndRefKey(type, refKey)
                .orElseGet(() -> notificationLogRepository.save(
                        NotificationLog.start(type, refKey, title, body, null, null, LocalDateTime.now(clock))));
        log.add(result.target(), result.success(), result.fail());
    }
}
