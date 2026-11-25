package com.mercury.backend.book.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.mercury.backend.sync.collector.FailMessage;
import com.mercury.backend.sync.domain.SyncCounts;
import com.mercury.backend.sync.domain.SyncType;
import com.mercury.backend.sync.domain.TriggerType;
import com.mercury.backend.sync.service.SyncLogService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/*
 * [6.6] 매일 00:01(서울) 오늘의 책 뽑기 (ERD 4-24 "매일 0시 직후 1번", DATA-01 수집 기록 TODAY_BOOK)
 * 이 작업이 실패해도 괜찮아요: 그날 처음 들어온 요청이 TodayBookService에서 대신 뽑아요
 * 기록: data_sync_log에 TODAY_BOOK 한 줄 (관리자 화면 수집 기록 ADM-02에 보임)
 * 시각을 바꾸려면 실행 옵션 --sync.today-book.cron="0 0/5 * * * *" (5분마다, 테스트용), "-"면 꺼짐
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TodayBookScheduler {

    private final TodayBookService todayBookService;
    private final SyncLogService syncLogService;
    private final Clock clock;

    @Scheduled(cron = "${sync.today-book.cron:0 1 0 * * *}", zone = "Asia/Seoul")
    public void pickToday() {
        LocalDate today = LocalDate.now(clock);
        Long logId = syncLogService.start(SyncType.TODAY_BOOK, TriggerType.SCHEDULED, null);
        try {
            Optional<String> isbn = todayBookService.pickIfAbsent(today);
            if (isbn.isEmpty()) {
                syncLogService.fail(logId, 0, 0, "인기 대출(전체 연령·전체 성별) 목록이 없어 오늘의 책을 못 뽑음");
                return;
            }
            // received 1 = 후보에서 1권, saved 1 = 오늘 줄 1개 (이미 있었어도 1)
            syncLogService.succeed(logId, new SyncCounts(0, 1, 1, 0, 0, 0, 0, today + " " + isbn.get()), List.of());
            log.info("오늘의 책 {} {}", today, isbn.get());
        } catch (RuntimeException e) {
            log.warn("오늘의 책 뽑기 실패 (첫 요청 때 다시 뽑음): {}", FailMessage.of(e));
            syncLogService.fail(logId, 0, 0, FailMessage.of(e));
        }
    }
}
