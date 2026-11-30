package com.mercury.backend.sync.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.sync.domain.DataSyncIssue;
import com.mercury.backend.sync.domain.DataSyncLog;
import com.mercury.backend.sync.domain.SyncStatus;
import com.mercury.backend.sync.domain.SyncType;
import com.mercury.backend.sync.repository.DataSyncIssueRepository;
import com.mercury.backend.sync.repository.DataSyncLogRepository;

import lombok.RequiredArgsConstructor;

/*
 * [8.2] 관리자 화면이 수집 기록을 읽는 곳 (API-ADM-02·03)
 * 적기(SyncLogService)와 읽기를 나눠 둠 → 수집 코드(5.2b·6.1·6.4)는 하나도 안 바뀜
 * data_sync_log·data_sync_issue는 sync 패키지 표라서 admin 컨트롤러는 이 서비스를 불러요 (패키지 개편안 2장)
 */
@Service
@RequiredArgsConstructor
public class SyncLogQueryService {

    static final int DAYS = 30;        // "최근 30일" (API-ADM-02)
    static final int MAX_SIZE = 100;   // 한 번에 최대 100줄 (회원 목록과 같은 규칙)

    private final DataSyncLogRepository logRepository;
    private final DataSyncIssueRepository issueRepository;
    private final Clock clock;

    /* API-ADM-02 최근 30일 수집 기록. type·status는 없어도 됨 */
    @Transactional(readOnly = true)
    public Page<DataSyncLog> search(SyncType type, SyncStatus status, int page, int size) {
        if (page < 0) {
            throw invalid("page");
        }
        if (size < 1 || size > MAX_SIZE) {
            throw invalid("size");
        }
        LocalDateTime from = LocalDateTime.now(clock).minusDays(DAYS);   // 지금부터 30일 전
        return logRepository.searchSince(from, type, status, PageRequest.of(page, size));
    }

    /* API-ADM-03 그 수집의 제외·보정 줄. 없는 기록 번호면 404 */
    @Transactional(readOnly = true)
    public List<DataSyncIssue> issues(Long logId) {
        if (!logRepository.existsById(logId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        return issueRepository.findBySyncLogIdOrderByIdAsc(logId);
    }

    /* 2시간 넘은 RUNNING인지 판단할 "지금" (응답 stale 칸용) */
    public LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    private static BusinessException invalid(String field) {
        return new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", field));
    }

    /* [6단계] 종류마다 가장 최근 기록 하나 (대시보드 API-ADM-01). 한 번도 안 돈 종류는 빠짐 */
    @Transactional(readOnly = true)
    public List<DataSyncLog> latestByType() {
        List<DataSyncLog> result = new ArrayList<>();
        for (SyncType type : SyncType.values()) {
            logRepository.findFirstBySyncTypeOrderByStartedAtDesc(type).ifPresent(result::add);
        }
        return result;
    }
}
