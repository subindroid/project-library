package com.mercury.backend.sync.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.sync.domain.DataSyncIssue;
import com.mercury.backend.sync.domain.DataSyncLog;
import com.mercury.backend.sync.domain.SyncCounts;
import com.mercury.backend.sync.domain.SyncStatus;
import com.mercury.backend.sync.domain.SyncType;
import com.mercury.backend.sync.domain.TriggerType;
import com.mercury.backend.sync.dto.IssueData;
import com.mercury.backend.sync.repository.DataSyncIssueRepository;
import com.mercury.backend.sync.repository.DataSyncLogRepository;

import lombok.RequiredArgsConstructor;

/*
 * [5.2b] data_sync_log·data_sync_issue 적기 (규칙 0-2·0-3)
 * 메서드마다 트랜잭션이 따로예요. 그래서 도서관 반영(LibrarySyncService)이 실패해서 되돌아가도
 * "RUNNING → FAILED" 기록은 남아요.
 */
@Service
@RequiredArgsConstructor
public class SyncLogService {

    private final DataSyncLogRepository logRepository;
    private final DataSyncIssueRepository issueRepository;
    private final Clock clock;

    /*
     * 시작: RUNNING 한 줄 만들고 번호를 돌려줌
     * 같은 종류가 RUNNING이면 409 SYNC_RUNNING. 단 2시간 넘은 RUNNING(서버가 꺼졌던 것)은 FAILED로 정리하고 시작 (11/9 D2)
     */
    @Transactional
    public Long start(SyncType type, TriggerType trigger, Long triggeredBy) {
        LocalDateTime now = LocalDateTime.now(clock);
        for (DataSyncLog running : logRepository.findBySyncTypeAndStatus(type, SyncStatus.RUNNING)) {
            if (!running.isStale(now)) {
                throw new BusinessException(ErrorCode.SYNC_RUNNING);
            }
            running.fail(running.getRetryCount(), running.getReceivedCount(), "2시간 넘게 끝나지 않아 실패로 정리(서버가 꺼졌을 수 있음)", now);
        }
        return logRepository.save(DataSyncLog.start(type, trigger, triggeredBy, now)).getId();
    }

    /* 지금 이 종류가 도는 중인가 (2시간 넘은 건 안 셈) */
    @Transactional(readOnly = true)
    public boolean isRunning(SyncType type) {
        LocalDateTime now = LocalDateTime.now(clock);
        return logRepository.findBySyncTypeAndStatus(type, SyncStatus.RUNNING).stream().anyMatch(l -> !l.isStale(now));
    }

    /* 안전장치용: 이 종류의 마지막 성공 때 받은 건수 (처음이면 null) */
    @Transactional(readOnly = true)
    public Integer lastSuccessReceived(SyncType type) {
        return logRepository.findFirstBySyncTypeAndStatusOrderByStartedAtDesc(type, SyncStatus.SUCCESS)
                .map(DataSyncLog::getReceivedCount)
                .orElse(null);
    }

    /* 성공: 건수 + 이슈 줄 저장 */
    @Transactional
    public void succeed(Long logId, SyncCounts counts, List<IssueData> issues) {
        DataSyncLog log = logRepository.findById(logId).orElseThrow();
        log.succeed(counts, LocalDateTime.now(clock));
        issueRepository.saveAll(issues.stream()
                .map(i -> new DataSyncIssue(logId, i.type(), i.ruleCode(), i.targetKey(), i.rawValue(), i.reason()))
                .toList());
    }

    /* 실패: 원인만. 이슈 줄은 안 남김(도서관 표도 안 바뀌었으니까) */
    @Transactional
    public void fail(Long logId, int retryCount, int receivedCount, String message) {
        logRepository.findById(logId).orElseThrow()
                .fail(retryCount, receivedCount, message, LocalDateTime.now(clock));
    }
}