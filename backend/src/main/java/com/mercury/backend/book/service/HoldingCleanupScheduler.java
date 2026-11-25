package com.mercury.backend.book.service;

import java.time.Clock;
import java.time.LocalDateTime;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/*
 * [6.5] 7일 지난 소장 조회 지우기 (규칙 C9, 보관 기간 7장). 매일 03:00 서울 시각
 * holding_library는 DB가 같이 지워요(ON DELETE CASCADE)
 * @Scheduled를 켜는 스위치(@EnableScheduling)는 5.2b의 SyncConfig에 이미 있어요
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class HoldingCleanupScheduler {

    static final int KEEP_DAYS = 7;

    private final HoldingWriter holdingWriter;
    private final Clock clock;

    @Scheduled(cron = "${holding.cleanup.cron:0 0 3 * * *}", zone = "Asia/Seoul")
    public void deleteOld() {
        int deleted = holdingWriter.deleteOlderThan(LocalDateTime.now(clock).minusDays(KEEP_DAYS));
        log.info("7일 지난 소장 조회 {}줄 지움", deleted);
    }
}
