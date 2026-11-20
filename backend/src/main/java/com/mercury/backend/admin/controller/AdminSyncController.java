package com.mercury.backend.admin.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.mercury.backend.admin.dto.SyncJobRequest;
import com.mercury.backend.global.common.ApiResponse;
import com.mercury.backend.sync.service.SyncJobService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/*
 * 관리자 수동 수집 A1 (API-ADM-04). /api/admin/** 는 SecurityConfig가 ADMIN만 들여보냄
 * 202 Accepted = "받았고, 뒤에서 하는 중". 결과는 data_sync_log에서 봐요
 */
@RestController
@RequiredArgsConstructor
public class AdminSyncController {

    private final SyncJobService syncJobService;

    @PostMapping("/api/admin/sync-jobs")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ApiResponse<Void> requestSync(@Valid @RequestBody SyncJobRequest request,
            @AuthenticationPrincipal Long adminId) {
        syncJobService.request(request.type(), adminId);
        return ApiResponse.ok(null);
    }
}