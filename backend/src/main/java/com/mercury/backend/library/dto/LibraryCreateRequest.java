package com.mercury.backend.library.dto;

import java.math.BigDecimal;

import com.mercury.backend.library.domain.LendingType;
import com.mercury.backend.library.domain.LibraryType;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/*
 * [8.2] API-ADM-07 POST /api/admin/libraries 요청 (source = MANUAL)
 * 예) { "name": "새솔작은도서관", "libraryType": "SMALL", "districtCode": "0011",
 *       "address": "서울특별시 마포구 …", "lat": 37.55, "lng": 126.91 }
 * 좌표는 없어도 돼요(지도에만 안 나옴). 있으면 둘 다 + 서울 안. 주소로 좌표 찾기는 ADM-18
 */
public record LibraryCreateRequest(
        @NotBlank @Size(max = 100) String name,
        @NotNull LibraryType libraryType,
        @NotBlank @Size(max = 4) String districtCode,
        @NotBlank @Size(max = 200) String address,
        @Size(max = 50) String phone,
        @Size(max = 300) String homepageUrl,
        BigDecimal lat,
        BigDecimal lng,
        LendingType lendingType,       // 없으면 LENDABLE
        @Size(max = 200) String notice) {
}
