package com.mercury.backend.sync.service;

import java.util.Map;

import org.springframework.stereotype.Service;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.sync.collector.LibraryCollector;
import com.mercury.backend.sync.domain.SyncType;
import com.mercury.backend.sync.domain.TriggerType;

import lombok.RequiredArgsConstructor;

/*
 * [5.2b] 관리자 수동 실행 (API-ADM-04). 지금은 LIBRARY만
 * EVENT·POPULAR·TRENDING·HOLIDAY는 그 수집을 만들 때 여기에 한 줄씩 더해요
 */
@Service
@RequiredArgsConstructor
public class SyncJobService {

    private final LibraryCollector libraryCollector;
    private final SyncLogService syncLogService;

    public void request(String type, Long adminId) {
        if (!"LIBRARY".equals(type)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", "type"));
        }
        if (syncLogService.isRunning(SyncType.LIBRARY_PUBLIC) || syncLogService.isRunning(SyncType.LIBRARY_SMALL)) {
            throw new BusinessException(ErrorCode.SYNC_RUNNING);
        }
        libraryCollector.collectAllAsync(TriggerType.MANUAL, adminId);   // 뒤에서 돌고, 여기는 바로 끝남
    }
}