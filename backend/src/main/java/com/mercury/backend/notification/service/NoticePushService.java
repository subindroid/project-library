package com.mercury.backend.notification.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.notification.domain.Notice;
import com.mercury.backend.notification.domain.NotificationLog;
import com.mercury.backend.notification.domain.NotificationType;
import com.mercury.backend.notification.dto.PushMessage;
import com.mercury.backend.notification.dto.PushSendResult;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/*
 * [8.3] API-ADM-16 공지 전체 푸시 (ADM-06 ④). 7.5 부품을 그대로 씀
 *
 * 흐름 (막히는 순서대로)
 *   ① 공지 찾기                         없으면 404 NOTICE_NOT_FOUND
 *   ② 숨긴 공지인가                     숨겼으면 400 {field:"visible"} (알림을 눌러도 공지가 안 보이니까)
 *   ③ 밤 9시~아침 9시인가 (QuietHours)  409 PUSH_QUIET_HOURS   ← 12/1 수빈 결정 (S15 약속과 같게)
 *   ④ 서버에 VAPID 키가 있나            없으면 503 PUSH_UNAVAILABLE (오늘 자리를 잡기 "전에" 봐야 키를 넣고 다시 보낼 수 있음)
 *   ⑤ 오늘 자리 잡기 claim(NOTICE, "2026-12-03")  이미 있으면 409 NOTICE_PUSH_ALREADY_SENT (하루 1회, DB UQ)
 *   ⑥ 구독 전부에 보내기 sendToAll       (공지는 알림 끄기가 없음, NOTI-03 ②)
 *   ⑦ 숫자 채우기 finish → 그 줄을 돌려줌 (화면이 "받음 3 / 실패 0"을 바로 보여 줄 수 있게)
 *
 * @Transactional을 일부러 안 붙임: claim이 자기 트랜잭션으로 바로 INSERT해야 하고(7.5 NotificationLogService 주석),
 * 보내는 동안(HTTP 여러 번) DB 연결을 붙잡지 않게 (PushSender 주석과 같은 이유)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NoticePushService {

    static final int BODY_MAX = 80;        // 알림 내용 = 본문 앞 80자 [제안] (폰 알림은 2~3줄만 보여서)

    private final NoticeService noticeService;
    private final PushSender pushSender;
    private final NotificationLogService notificationLogService;
    private final Clock clock;

    public NotificationLog push(Long noticeId, Long adminId) {
        Notice notice = noticeService.get(noticeId);                                    // ①
        if (!notice.isVisible()) {                                                      // ②
            throw new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", "visible"));
        }
        LocalDateTime now = LocalDateTime.now(clock);
        if (QuietHours.isQuiet(now.toLocalTime())) {                                    // ③
            throw new BusinessException(ErrorCode.PUSH_QUIET_HOURS);
        }
        if (!pushSender.isEnabled()) {                                                  // ④
            throw new BusinessException(ErrorCode.PUSH_UNAVAILABLE);
        }
        PushMessage message = message(notice);
        Long logId = notificationLogService.claim(NotificationType.NOTICE, now.toLocalDate().toString(),   // ⑤
                        message.title(), message.body(), notice.getId(), adminId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOTICE_PUSH_ALREADY_SENT));
        PushSendResult result = pushSender.sendToAll(message);                          // ⑥
        notificationLogService.finish(logId, result);                                   // ⑦
        log.info("공지 {} 전체 알림: 보냄 {} / 받음 {} / 실패 {} (관리자 {})",
                notice.getId(), result.target(), result.success(), result.fail(), adminId);
        return notificationLogService.get(logId);
    }

    /*
     * 알림 내용 [제안]
     *   제목 "[공지] 서버 점검 안내"  내용 = 본문 앞 80자(줄바꿈은 띄어쓰기로)
     *   누르면 /notices?open=12 → 공지 화면이 그 공지 창을 바로 엶 (홈 공지 띠 NoticeBanner와 같은 주소)
     *   tag "notice-12": 같은 공지 알림이 두 개 쌓이지 않게
     */
    static PushMessage message(Notice notice) {
        String body = notice.getContent().replaceAll("\\s+", " ").strip();   // 줄바꿈·여러 칸 → 한 칸
        if (body.length() > BODY_MAX) {
            body = body.substring(0, BODY_MAX) + "…";
        }
        return new PushMessage("[공지] " + notice.getTitle(), body,
                "/notices?open=" + notice.getId(), "notice-" + notice.getId());
    }
}
