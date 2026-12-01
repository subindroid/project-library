package com.mercury.backend.notification.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/*
 * [7.5] 자동 알림 시각 [제안]
 * 수집 바로 뒤가 아니라 아침 9시에 보내요. 행사 수집은 05:00, 인기 대출은 03:00이라 바로 보내면 새벽에 폰이 울려서
 *   NOTI-01 새 행사:   매일 09:00 (그 사이 들어온 새 행사를 도서관별로)
 *   NOTI-02 인기 도서: 매일 09:10 (이번 달 수집이 끝났고 아직 안 보냈을 때만 → 실제로는 한 달에 한 번)
 * 시험할 때 바꾸기: --notify.event.cron="0 * * * * *" (1분마다). "-"를 넣으면 꺼져요 (SyncScheduler와 같음)
 * 오류가 나도 다음 날 다시 돌도록 여기서 잡아서 로그만 남김
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PushScheduler {

    private final EventPushService eventPushService;
    private final PopularPushService popularPushService;

    @Scheduled(cron = "${notify.event.cron:0 0 9 * * *}", zone = "Asia/Seoul")
    public void newEvents() {
        try {
            eventPushService.notifyNewEvents();
        } catch (RuntimeException e) {
            log.warn("새 행사 알림 실패: {}", e.getClass().getSimpleName());
        }
    }

    @Scheduled(cron = "${notify.popular.cron:0 10 9 * * *}", zone = "Asia/Seoul")
    public void popularMonthly() {
        try {
            popularPushService.notifyMonthly();
        } catch (RuntimeException e) {
            log.warn("인기 도서 알림 실패: {}", e.getClass().getSimpleName());
        }
    }
}
