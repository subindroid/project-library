package com.mercury.backend.library.dto;

import java.util.List;

import com.mercury.backend.library.domain.District;
import com.mercury.backend.library.domain.DistrictAdjacency;

/*
 * API-COMMON-02 구 목록 한 줄: { "code": "0011", "name": "마포구", "adjacent": ["0012", "0014", "0016"] }
 * [6.5] adjacent = 옆 구 코드 (소장 시트 [옆 구도 보기]. 화면이 받은 소장 목록 안에서 거르기만 함)
 */
public record DistrictResponse(String code, String name, List<String> adjacent) {

    public static DistrictResponse from(District district) {
        return new DistrictResponse(district.getCode(), district.getName(), DistrictAdjacency.of(district.getCode()));
    }
}
