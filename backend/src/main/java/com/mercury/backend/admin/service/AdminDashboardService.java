package com.mercury.backend.admin.service;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.mercury.backend.admin.dto.AdminDashboardResponse;
import com.mercury.backend.admin.dto.AdminDashboardResponse.ApiUsage;
import com.mercury.backend.admin.dto.AdminDashboardResponse.LastSync;
import com.mercury.backend.admin.dto.AdminDashboardResponse.NaruTotal;
import com.mercury.backend.admin.dto.AdminDashboardResponse.Todo;
import com.mercury.backend.event.service.EventAdminService;
import com.mercury.backend.global.config.TimeConfig;
import com.mercury.backend.library.service.CodeLinkAdminService;
import com.mercury.backend.library.service.LibraryAdminService;
import com.mercury.backend.sync.service.SyncLogQueryService;
import com.mercury.backend.usage.domain.ApiUsageDaily;
import com.mercury.backend.usage.service.ApiUsageService;

/*
 * [8.2] 관리자 첫 화면 요약 (API-ADM-01)
 * 여러 패키지(usage·library·event·sync)의 service에서 숫자만 모아요. 표를 직접 안 읽음
 * → 패키지 개편안 1장 "admin/service = 여러 도메인을 모으는 것만(대시보드 요약 등)"
 * 각 service가 자기 트랜잭션(readOnly)을 가지니 여기는 @Transactional 없음
 */
@Service
public class AdminDashboardService {

    static final double WARN_RATIO = 0.8;   // 한도의 80%면 경고 (NFR-10)

    private final ApiUsageService apiUsageService;
    private final LibraryAdminService libraryAdminService;
    private final CodeLinkAdminService codeLinkAdminService;
    private final EventAdminService eventAdminService;
    private final SyncLogQueryService syncLogQueryService;
    private final int naruWarnAt;
    private final int naruStopAt;

    /* 정보나루 합계 기준 = API v2 2-8 예시 숫자(24,000 경고 / 28,500 멈춤). 바꾸려면 application.properties에 한 줄 */
    public AdminDashboardService(ApiUsageService apiUsageService, LibraryAdminService libraryAdminService,
            CodeLinkAdminService codeLinkAdminService, EventAdminService eventAdminService,
            SyncLogQueryService syncLogQueryService,
            @Value("${usage.naru-total.warn-at:24000}") int naruWarnAt,
            @Value("${usage.naru-total.stop-at:28500}") int naruStopAt) {
        this.apiUsageService = apiUsageService;
        this.libraryAdminService = libraryAdminService;
        this.codeLinkAdminService = codeLinkAdminService;
        this.eventAdminService = eventAdminService;
        this.syncLogQueryService = syncLogQueryService;
        this.naruWarnAt = naruWarnAt;
        this.naruStopAt = naruStopAt;
    }

    public AdminDashboardResponse summary() {
        List<ApiUsageDaily> rows = apiUsageService.today();
        List<ApiUsage> usage = rows.stream()
                .map(r -> new ApiUsage(r.getApiName(), r.getCallCount(), r.getDailyLimit(), seoul(r.getStoppedAt()),
                        isWarning(r.getCallCount(), r.getDailyLimit())))
                .toList();

        int naru = rows.stream()
                .filter(r -> r.getApiName().name().startsWith("NARU_"))   // NARU_HOLDING·DETAIL·BATCH·SPARE
                .mapToInt(ApiUsageDaily::getCallCount)
                .sum();
        NaruTotal naruTotal = new NaruTotal(naru, naruWarnAt, naruStopAt, naru >= naruWarnAt);

        Todo todo = new Todo(libraryAdminService.countParseFail(), eventAdminService.countUnmatched(),
                eventAdminService.countFeeUnknown(), codeLinkAdminService.countNeedReview());

        LocalDateTime now = syncLogQueryService.now();
        List<LastSync> lastSync = syncLogQueryService.latestByType().stream()
                .map(l -> new LastSync(l.getSyncType(), l.getStatus(), l.isStale(now), seoul(l.getStartedAt()),
                        seoul(l.getEndedAt())))
                .toList();

        return new AdminDashboardResponse(usage, naruTotal, todo, lastSync);
    }

    /* 한도가 있고 80% 이상이면 경고. 예) 한도 400, 320번 → true */
    static boolean isWarning(int callCount, Integer dailyLimit) {
        return dailyLimit != null && callCount >= dailyLimit * WARN_RATIO;
    }

    private static OffsetDateTime seoul(LocalDateTime t) {
        return t == null ? null : t.atZone(TimeConfig.SEOUL).toOffsetDateTime();
    }
}
