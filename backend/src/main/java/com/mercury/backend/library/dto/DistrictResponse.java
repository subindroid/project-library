package com.mercury.backend.library.dto;

import com.mercury.backend.library.domain.District;

/*
 * API-COMMON-02 구 목록 한 줄: { "code": "0011", "name": "마포구" }
 * 옆 구(adjacent)는 소장 조회(BOOK-05) 때 추가 [제안]
 */
public record DistrictResponse(String code, String name) {

    public static DistrictResponse from(District district) {
        return new DistrictResponse(district.getCode(), district.getName());
    }
}