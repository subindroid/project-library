package com.mercury.backend.sync.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mercury.backend.sync.domain.DataSyncLog;
import com.mercury.backend.sync.domain.SyncStatus;
import com.mercury.backend.sync.domain.SyncType;

public interface DataSyncLogRepository extends JpaRepository<DataSyncLog, Long> {

    // 이 종류에서 지금 도는 중(RUNNING)인 기록 (보통 0개, 서버가 꺼졌으면 남아 있을 수 있음)
    List<DataSyncLog> findBySyncTypeAndStatus(SyncType syncType, SyncStatus status);

    // 이 종류의 마지막 성공 기록 (안전장치: 지난번 받은 건수와 비교)
    Optional<DataSyncLog> findFirstBySyncTypeAndStatusOrderByStartedAtDesc(SyncType syncType, SyncStatus status);

    /*
     * [8.2] 관리자 수집 기록 (API-ADM-02): from 이후 시작한 기록, 최근 것부터
     * type·status가 null이면 그 조건은 안 씀 (회원 목록 searchActive와 같은 방법)
     */
    @Query("""
            select l from DataSyncLog l
            where l.startedAt >= :from
              and (:type is null or l.syncType = :type)
              and (:status is null or l.status = :status)
            order by l.startedAt desc, l.id desc
            """)
    Page<DataSyncLog> searchSince(@Param("from") LocalDateTime from, @Param("type") SyncType type,
            @Param("status") SyncStatus status, Pageable pageable);

    // [8.2] 이 종류의 가장 최근 기록 하나 (대시보드 "마지막 수집", 성공·실패 상관없이)
    Optional<DataSyncLog> findFirstBySyncTypeOrderByStartedAtDesc(SyncType syncType);
}
