package com.mercury.backend.library.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mercury.backend.global.common.ApiResponse;
import com.mercury.backend.library.dto.DistrictResponse;
import com.mercury.backend.library.service.DistrictService;

import lombok.RequiredArgsConstructor;

/* API-COMMON-02 GET /api/districts 구 목록 (누구나) */
@RestController
@RequiredArgsConstructor
public class DistrictController {

    private final DistrictService districtService;

    @GetMapping("/api/districts")
    public ApiResponse<List<DistrictResponse>> getDistricts() {
        return ApiResponse.ok(districtService.getDistricts());
    }
}