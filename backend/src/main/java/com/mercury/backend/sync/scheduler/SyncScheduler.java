package com.mercury.backend.sync.scheduler;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.mercury.backend.sync.collector.LibraryCollector;
import com.mercury.backend.sync.domain.TriggerType;

import lombok.RequiredArgsConstructor;

/*
 * [5.2b] 정해진 시각에 수집 시작 (규칙 0-3 표). 지금은 도서관만
 * cron = 초 분 시 일 월 요일. "0 0 4 * * MON" = 매주 월요일 04:00:00 (서울 시각)
 * 바꾸고 싶으면 application.properties나 .env 없이도 실행 옵션으로: --sync.library.cron="0 0/5 * * * *" (5분마다, 테스트용)
 * "-"를 넣으면 꺼져요: --sync.library.cron=-
 */
@Component
@RequiredArgsConstructor
public class SyncScheduler {

    private final LibraryCollector libraryCollector;

    @Scheduled(cron = "${sync.library.cron:0 0 4 * * MON}", zone = "Asia/Seoul")
    public void collectLibraries() {
        libraryCollector.collectAll(TriggerType.SCHEDULED, null);
    }
}