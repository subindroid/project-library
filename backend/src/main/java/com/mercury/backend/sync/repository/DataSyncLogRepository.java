package com.mercury.backend.sync.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mercury.backend.sync.domain.DataSyncLog;
import com.mercury.backend.sync.domain.SyncStatus;
import com.mercury.backend.sync.domain.SyncType;

public interface DataSyncLogRepository extends JpaRepository<DataSyncLog, Long> {

    // 이 종류에서 지금 도는 중(RUNNING)인 기록 (보통 0개, 서버가 꺼졌으면 남아 있을 수 있음)
    List<DataSyncLog> findBySyncTypeAndStatus(SyncType syncType, SyncStatus status);

    // 이 종류의 마지막 성공 기록 (안전장치: 지난번 받은 건수와 비교)
    Optional<DataSyncLog> findFirstBySyncTypeAndStatusOrderByStartedAtDesc(SyncType syncType, SyncStatus status);
}