package com.mercury.backend.sync.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mercury.backend.sync.domain.DataSyncIssue;

public interface DataSyncIssueRepository extends JpaRepository<DataSyncIssue, Long> {

    // 한 수집 기록의 줄들 (관리자 ADM-03, 테스트 확인용)
    List<DataSyncIssue> findBySyncLogIdOrderByIdAsc(Long syncLogId);
}