package com.mercury.backend.sync.service;

import java.util.Map;

import org.springframework.stereotype.Service;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.sync.collector.HolidayCollector;
import com.mercury.backend.sync.collector.LibraryCollector;
import com.mercury.backend.sync.collector.PopularCollector;
import com.mercury.backend.sync.collector.TrendingCollector;
import com.mercury.backend.sync.domain.SyncType;
import com.mercury.backend.sync.domain.TriggerType;
import com.mercury.backend.sync.collector.EventCollector;

import lombok.RequiredArgsConstructor;

/*
 * 관리자 수동 실행 (API-ADM-04): LIBRARY / POPULAR / TRENDING / HOLIDAY
 * EVENT는 6.1 행사 수집을 만들 때 한 줄 더해요
 * 같은 종류가 도는 중이면 409, 아니면 뒤에서 돌리고(@Async) 바로 끝남 → 컨트롤러가 202
 */
@Service
@RequiredArgsConstructor
public class SyncJobService {

    private final LibraryCollector libraryCollector;
    private final PopularCollector popularCollector;
    private final TrendingCollector trendingCollector;
    private final HolidayCollector holidayCollector;
    private final SyncLogService syncLogService;
    private final EventCollector eventCollector;

    public void request(String type, Long adminId) {
        switch (type) {
            case "LIBRARY" -> {
                checkNotRunning(SyncType.LIBRARY_PUBLIC, SyncType.LIBRARY_SMALL);
                libraryCollector.collectAllAsync(TriggerType.MANUAL, adminId);
            }
            case "POPULAR" -> {
                checkNotRunning(SyncType.POPULAR);
                popularCollector.collectAsync(TriggerType.MANUAL, adminId);
            }
            case "TRENDING" -> {
                checkNotRunning(SyncType.TRENDING);
                trendingCollector.collectAsync(TriggerType.MANUAL, adminId);
            }
            case "HOLIDAY" -> {
                checkNotRunning(SyncType.HOLIDAY);
                holidayCollector.collectAsync(TriggerType.MANUAL, adminId);
            }
            case "EVENT" -> {                                       // [6.1]
                checkNotRunning(SyncType.EVENT);
                eventCollector.collectAsync(TriggerType.MANUAL, adminId);
            }
            default -> throw new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", "type"));
        }
    }

    private void checkNotRunning(SyncType... types) {
        for (SyncType t : types) {
            if (syncLogService.isRunning(t)) {
                throw new BusinessException(ErrorCode.SYNC_RUNNING);
            }
        }
    }
}