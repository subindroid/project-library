package com.mercury.backend.library.dto;

import java.math.BigDecimal;

import com.mercury.backend.library.domain.LendingType;
import com.mercury.backend.library.domain.LibraryStatus;
import com.mercury.backend.library.domain.LibraryType;

import jakarta.validation.constraints.Size;

/*
 * [8.2] API-ADM-08 PATCH /api/admin/libraries/{id} 요청. 보낸 칸만 바꿔요(안 보낸 칸 = null = 그대로)
 * 예) { "phone": "02-441-5411" }            → 전화만
 *     { "active": false }                    → 숨기기 (지우지 않음, 즐겨찾기 지킴)
 *     { "lat": 37.5665, "lng": 126.9780 }    → 좌표 (둘 다 보내야 함)
 *     { "homepageUrl": "" }                  → 홈페이지 지우기
 * 글자 길이 = DB 칸 길이 (schema.sql library)
 */
public record LibraryEditRequest(
        @Size(max = 100) String name,
        LibraryType libraryType,
        @Size(max = 4) String districtCode,
        @Size(max = 200) String address,
        @Size(max = 50) String phone,
        @Size(max = 300) String homepageUrl,
        BigDecimal lat,
        BigDecimal lng,
        LibraryStatus status,
        LendingType lendingType,
        @Size(max = 200) String notice,
        Boolean active) {
}
