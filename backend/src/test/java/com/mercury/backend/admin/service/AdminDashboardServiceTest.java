package com.mercury.backend.admin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

import com.mercury.backend.admin.dto.AdminDashboardResponse;
import com.mercury.backend.event.domain.MatchStatus;
import com.mercury.backend.event.repository.EventRepository;
import com.mercury.backend.event.service.EventAdminService;
import com.mercury.backend.global.config.TimeConfig;
import com.mercury.backend.library.domain.LibraryStatus;
import com.mercury.backend.library.repository.DistrictRepository;
import com.mercury.backend.library.repository.LibraryCodeLinkRepository;
import com.mercury.backend.library.repository.LibraryHoursRepository;
import com.mercury.backend.library.repository.LibraryRepository;
import com.mercury.backend.library.service.CodeLinkAdminService;
import com.mercury.backend.library.service.LibraryAdminService;
import com.mercury.backend.library.service.LibraryLookupService;
import com.mercury.backend.sync.domain.DataSyncLog;
import com.mercury.backend.sync.domain.SyncStatus;
import com.mercury.backend.sync.domain.SyncType;
import com.mercury.backend.sync.domain.TriggerType;
import com.mercury.backend.sync.repository.DataSyncIssueRepository;
import com.mercury.backend.sync.repository.DataSyncLogRepository;
import com.mercury.backend.sync.service.SyncLogQueryService;
import com.mercury.backend.usage.domain.ApiName;
import com.mercury.backend.usage.domain.ApiUsageDaily;
import com.mercury.backend.usage.repository.ApiUsageDailyRepository;
import com.mercury.backend.usage.service.ApiUsageService;

import tools.jackson.databind.json.JsonMapper;

/*
 * [8.2] API-ADM-01 대시보드 요약
 * 서비스 5개는 진짜, 그 안의 저장소(인터페이스)만 가짜. 시계는 12/1 10:00
 */
class AdminDashboardServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 1, 10, 0);
    private static final LocalDate TODAY = NOW.toLocalDate();

    private final Clock clock = Clock.fixed(NOW.atZone(TimeConfig.SEOUL).toInstant(), TimeConfig.SEOUL);
    private final ApiUsageDailyRepository usageRepository = mock(ApiUsageDailyRepository.class);
    private final LibraryRepository libraryRepository = mock(LibraryRepository.class);
    private final LibraryCodeLinkRepository codeLinkRepository = mock(LibraryCodeLinkRepository.class);
    private final EventRepository eventRepository = mock(EventRepository.class);
    private final DataSyncLogRepository logRepository = mock(DataSyncLogRepository.class);

    private final AdminDashboardService service = new AdminDashboardService(
            new ApiUsageService(usageRepository, clock, 400, 100, 500, 2500, 30000, 450),
            new LibraryAdminService(libraryRepository, mock(LibraryHoursRepository.class), codeLinkRepository,
                    mock(DistrictRepository.class)),
            new CodeLinkAdminService(codeLinkRepository, libraryRepository, mock(DistrictRepository.class),
                    JsonMapper.builder().build(), clock),
            new EventAdminService(eventRepository, new LibraryLookupService(libraryRepository, codeLinkRepository), clock),
            new SyncLogQueryService(logRepository, mock(DataSyncIssueRepository.class), clock),
            24000, 28500);

    private static ApiUsageDaily usage(ApiName name, int count, Integer limit) {
        ApiUsageDaily u = BeanUtils.instantiateClass(ApiUsageDaily.class);
        ReflectionTestUtils.setField(u, "apiName", name);
        ReflectionTestUtils.setField(u, "usageDate", TODAY);
        ReflectionTestUtils.setField(u, "callCount", count);
        ReflectionTestUtils.setField(u, "dailyLimit", limit);
        return u;
    }

    @Test
    void 숫자를_모아서_한_번에_준다() {
        when(usageRepository.findByUsageDateOrderByApiNameAsc(TODAY)).thenReturn(List.of(
                usage(ApiName.NARU_HOLDING, 320, 400),   // 80% → 경고
                usage(ApiName.NARU_DETAIL, 40, 100),
                usage(ApiName.AI, 12, null)));            // 한도 없음 → 경고 없음
        when(libraryRepository.countByActiveTrueAndHoursParseOkFalseAndStatus(LibraryStatus.OPEN)).thenReturn(25L);
        when(eventRepository.countByHiddenFalseAndEndDateGreaterThanEqualAndMatchStatus(TODAY, MatchStatus.UNMATCHED))
                .thenReturn(3L);
        when(eventRepository.countByHiddenFalseAndEndDateGreaterThanEqualAndFreeIsNull(TODAY)).thenReturn(7L);
        when(codeLinkRepository.countNeedReview()).thenReturn(2L);
        DataSyncLog event = DataSyncLog.start(SyncType.EVENT, TriggerType.SCHEDULED, null, NOW.minusHours(5));
        when(logRepository.findFirstBySyncTypeOrderByStartedAtDesc(any())).thenReturn(Optional.empty());
        when(logRepository.findFirstBySyncTypeOrderByStartedAtDesc(eq(SyncType.EVENT))).thenReturn(Optional.of(event));

        AdminDashboardResponse res = service.summary();

        assertThat(res.apiUsage()).hasSize(3);
        assertThat(res.apiUsage().get(0).warning()).isTrue();
        assertThat(res.apiUsage().get(1).warning()).isFalse();
        assertThat(res.apiUsage().get(2).warning()).isFalse();
        assertThat(res.naruTotal().callCount()).isEqualTo(360);            // NARU_만 더함 (AI 12는 빼고)
        assertThat(res.naruTotal().warning()).isFalse();
        assertThat(res.todo()).isEqualTo(new AdminDashboardResponse.Todo(25, 3, 7, 2));
        assertThat(res.lastSync()).hasSize(1);                              // 기록 있는 종류만
        assertThat(res.lastSync().get(0).status()).isEqualTo(SyncStatus.RUNNING);
        assertThat(res.lastSync().get(0).stale()).isTrue();                 // 5시간째 도는 중
    }

    @Test
    void 오늘_부른_게_없으면_빈_목록과_0() {
        when(usageRepository.findByUsageDateOrderByApiNameAsc(TODAY)).thenReturn(List.of());
        when(logRepository.findFirstBySyncTypeOrderByStartedAtDesc(any())).thenReturn(Optional.empty());

        AdminDashboardResponse res = service.summary();

        assertThat(res.apiUsage()).isEmpty();
        assertThat(res.naruTotal().callCount()).isZero();
        assertThat(res.lastSync()).isEmpty();
    }

    @Test
    void 경고_기준은_80퍼센트() {
        assertThat(AdminDashboardService.isWarning(79, 100)).isFalse();
        assertThat(AdminDashboardService.isWarning(80, 100)).isTrue();
        assertThat(AdminDashboardService.isWarning(30000, null)).isFalse();
    }
}
