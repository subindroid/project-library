package com.mercury.backend.sync.scheduler;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.mercury.backend.sync.collector.HolidayCollector;
import com.mercury.backend.sync.collector.LibraryCollector;
import com.mercury.backend.sync.collector.PopularCollector;
import com.mercury.backend.sync.collector.TrendingCollector;
import com.mercury.backend.sync.domain.TriggerType;
import com.mercury.backend.sync.collector.EventCollector;

import lombok.RequiredArgsConstructor;

/*
 * 정해진 시각에 수집 시작 (데이터 점검 규칙 0-3 표)
 * cron = 초 분 시 일 월 요일 (서울 시각). 예) "0 0 4 * * MON" = 매주 월요일 04:00:00
 * 바꾸고 싶으면 실행 옵션으로: --sync.popular.cron="0 0/5 * * * *" (5분마다, 테스트용). "-"를 넣으면 꺼져요
 */
@Component
@RequiredArgsConstructor
public class SyncScheduler {

    private final LibraryCollector libraryCollector;
    private final PopularCollector popularCollector;
    private final TrendingCollector trendingCollector;
    private final HolidayCollector holidayCollector;
    private final EventCollector eventCollector;

    /* [5.2b] 도서관: 매주 월 04:00 */
    @Scheduled(cron = "${sync.library.cron:0 0 4 * * MON}", zone = "Asia/Seoul")
    public void collectLibraries() {
        libraryCollector.collectAll(TriggerType.SCHEDULED, null);
    }

    /* [6.4] 인기대출: 매월 5일 03:00 (확정, DATA-01) */
    @Scheduled(cron = "${sync.popular.cron:0 0 3 5 * *}", zone = "Asia/Seoul")
    public void collectPopular() {
        popularCollector.collect(TriggerType.SCHEDULED, null);
    }

    /* [6.4] 급상승: 매일 03:30 (매일은 확정, 시각은 제안) */
    @Scheduled(cron = "${sync.trending.cron:0 30 3 * * *}", zone = "Asia/Seoul")
    public void collectTrending() {
        trendingCollector.collect(TriggerType.SCHEDULED, null);
    }

    /* [6.4] 공휴일: 매월 1일 03:10 (매월은 확정, 시각은 제안) */
    @Scheduled(cron = "${sync.holiday.cron:0 10 3 1 * *}", zone = "Asia/Seoul")
    public void collectHolidays() {
        holidayCollector.collect(TriggerType.SCHEDULED, null);
    }

    /* [6.1] 문화행사: 매일 05:00 (확정, DATA-01) */
    @Scheduled(cron = "${sync.event.cron:0 0 5 * * *}", zone = "Asia/Seoul")
    public void collectEvents() {
        eventCollector.collect(TriggerType.SCHEDULED, null);
    }
}