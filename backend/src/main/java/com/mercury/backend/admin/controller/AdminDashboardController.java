package com.mercury.backend.admin.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mercury.backend.admin.dto.AdminDashboardResponse;
import com.mercury.backend.admin.service.AdminDashboardService;
import com.mercury.backend.global.common.ApiResponse;

import lombok.RequiredArgsConstructor;

/* [8.2] 관리자 첫 화면 A1 요약 (API-ADM-01). /api/admin/** 는 ADMIN만 */
@RestController
@RequiredArgsConstructor
public class AdminDashboardController {

    private final AdminDashboardService adminDashboardService;

    @GetMapping("/api/admin/dashboard")
    public ApiResponse<AdminDashboardResponse> dashboard() {
        return ApiResponse.ok(adminDashboardService.summary());
    }
}
