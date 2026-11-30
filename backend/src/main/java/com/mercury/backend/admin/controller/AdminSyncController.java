package com.mercury.backend.admin.controller;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.mercury.backend.admin.dto.AdminSyncIssueResponse;
import com.mercury.backend.admin.dto.AdminSyncLogResponse;
import com.mercury.backend.admin.dto.SyncJobRequest;
import com.mercury.backend.global.common.ApiResponse;
import com.mercury.backend.global.common.PageResponse;
import com.mercury.backend.sync.domain.SyncStatus;
import com.mercury.backend.sync.domain.SyncType;
import com.mercury.backend.sync.service.SyncJobService;
import com.mercury.backend.sync.service.SyncLogQueryService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/*
 * 관리자 수집 A1 (API-ADM-02·03·04). /api/admin/** 는 SecurityConfig가 ADMIN만 들여보냄
 * 202 Accepted = "받았고, 뒤에서 하는 중". 결과는 data_sync_log에서 봐요
 */
@RestController
@RequiredArgsConstructor
public class AdminSyncController {

    private final SyncJobService syncJobService;
    private final SyncLogQueryService syncLogQueryService;   // [8.2] 기록 읽기

    @PostMapping("/api/admin/sync-jobs")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ApiResponse<Void> requestSync(@Valid @RequestBody SyncJobRequest request,
            @AuthenticationPrincipal Long adminId) {
        syncJobService.request(request.type(), adminId);
        return ApiResponse.ok(null);
    }

    /* [8.2] API-ADM-02 GET /api/admin/sync-logs?type=EVENT&status=FAILED&page=0&size=30 (type·status는 없어도 됨) */
    @GetMapping("/api/admin/sync-logs")
    public ApiResponse<PageResponse<AdminSyncLogResponse>> syncLogs(
            @RequestParam(required = false) SyncType type,
            @RequestParam(required = false) SyncStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "30") int size) {
        LocalDateTime now = syncLogQueryService.now();   // 모든 줄을 같은 "지금"으로 stale 계산
        return ApiResponse.ok(PageResponse.of(
                syncLogQueryService.search(type, status, page, size).map(l -> AdminSyncLogResponse.from(l, now))));
    }

    /* [8.2] API-ADM-03 GET /api/admin/sync-logs/{id}/issues */
    @GetMapping("/api/admin/sync-logs/{id}/issues")
    public ApiResponse<List<AdminSyncIssueResponse>> syncIssues(@PathVariable Long id) {
        return ApiResponse.ok(syncLogQueryService.issues(id).stream().map(AdminSyncIssueResponse::from).toList());
    }
}
