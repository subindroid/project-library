package com.mercury.backend.sync.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import com.mercury.backend.global.config.TimeConfig;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.sync.domain.DataSyncIssue;
import com.mercury.backend.sync.domain.DataSyncLog;
import com.mercury.backend.sync.domain.IssueType;
import com.mercury.backend.sync.domain.SyncType;
import com.mercury.backend.sync.repository.DataSyncIssueRepository;
import com.mercury.backend.sync.repository.DataSyncLogRepository;

/*
 * [8.2] API-ADM-02·03 수집 기록 읽기
 * 가짜는 저장소(인터페이스) 2개만. 시계는 11/30 10:00 서울로 고정
 */
class SyncLogQueryServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 30, 10, 0);

    private final DataSyncLogRepository logRepository = mock(DataSyncLogRepository.class);
    private final DataSyncIssueRepository issueRepository = mock(DataSyncIssueRepository.class);
    private final Clock clock = Clock.fixed(NOW.atZone(TimeConfig.SEOUL).toInstant(), TimeConfig.SEOUL);
    private final SyncLogQueryService service = new SyncLogQueryService(logRepository, issueRepository, clock);

    @Test
    void 최근_30일만_묻는다() {
        Page<DataSyncLog> empty = new PageImpl<>(List.of());
        when(logRepository.searchSince(any(), any(), any(), any())).thenReturn(empty);

        service.search(SyncType.EVENT, null, 0, 30);

        // from = 11/30 10:00 - 30일 = 10/31 10:00, type = EVENT, status = null(조건 없음)
        verify(logRepository).searchSince(eq(LocalDateTime.of(2026, 10, 31, 10, 0)), eq(SyncType.EVENT), isNull(),
                any(Pageable.class));
    }

    @Test
    void 페이지_번호가_음수면_400() {
        assertThatThrownBy(() -> service.search(null, null, -1, 30))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_INPUT);
    }

    @Test
    void 한번에_100줄_넘게는_안된다() {
        assertThatThrownBy(() -> service.search(null, null, 0, 101))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.search(null, null, 0, 0))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void 없는_기록의_이슈를_물으면_404() {
        when(logRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> service.issues(99L))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.NOT_FOUND);
    }

    @Test
    void 있는_기록이면_이슈_줄을_돌려준다() {
        DataSyncIssue issue = new DataSyncIssue(5L, IssueType.EXCLUDED, "R1", "1234", "[폐관] 어린이도서관", "폐관 표시");
        when(logRepository.existsById(5L)).thenReturn(true);
        when(issueRepository.findBySyncLogIdOrderByIdAsc(5L)).thenReturn(List.of(issue));

        assertThat(service.issues(5L)).containsExactly(issue);
    }

    @Test
    void 지금은_고정한_시계() {
        assertThat(service.now()).isEqualTo(NOW);
    }
}
