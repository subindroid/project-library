package com.mercury.backend.sync.domain;

/* 수집이 끝났을 때 data_sync_log에 적을 건수 묶음 */
public record SyncCounts(
        int retryCount,
        int receivedCount,
        int savedCount,
        int fixedCount,
        int excludedCount,
        int deactivatedCount,
        int parseFailCount,
        String detail) {
}