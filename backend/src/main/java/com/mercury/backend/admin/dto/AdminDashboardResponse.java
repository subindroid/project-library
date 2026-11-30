package com.mercury.backend.admin.dto;

import java.time.OffsetDateTime;
import java.util.List;

import com.mercury.backend.sync.domain.SyncStatus;
import com.mercury.backend.sync.domain.SyncType;
import com.mercury.backend.usage.domain.ApiName;

/*
 * [8.2] API-ADM-01 GET /api/admin/dashboard 첫 화면 요약 (API v2 2-8 예시와 같은 모양)
 * apiUsage  = 오늘 외부 API 호출 수 (오늘 한 번도 안 부른 API는 없음)
 * naruTotal = 정보나루 용도(NARU_*) 합계와 경고·멈춤 기준 (NFR-10)
 * todo      = 처리할 건수 → 숫자를 누르면 각 목록 화면으로 (ADM-05 parseFail, ADM-12 matchStatus·feeUnknown, ADM-10)
 * lastSync  = 종류마다 마지막 수집 한 줄
 */
public record AdminDashboardResponse(
        List<ApiUsage> apiUsage,
        NaruTotal naruTotal,
        Todo todo,
        List<LastSync> lastSync) {

    /* warning = 한도의 80% 이상 (한도가 없으면 false). stoppedAt이 있으면 화면 "오늘 중단됨 (16:40)" */
    public record ApiUsage(ApiName apiName, int callCount, Integer dailyLimit, OffsetDateTime stoppedAt, boolean warning) {}

    public record NaruTotal(int callCount, int warnAt, int stopAt, boolean warning) {}

    public record Todo(long parseFail, long unmatchedEvents, long feeUnknownEvents, long codeLinkReview) {}

    /* finishedAt = 끝난 시각(도는 중이면 null). stale = 2시간 넘게 도는 중 */
    public record LastSync(SyncType type, SyncStatus status, boolean stale, OffsetDateTime startedAt,
            OffsetDateTime finishedAt) {}
}
