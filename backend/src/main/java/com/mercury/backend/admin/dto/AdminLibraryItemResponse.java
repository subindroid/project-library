package com.mercury.backend.admin.dto;

import java.time.OffsetDateTime;

import com.mercury.backend.global.config.TimeConfig;
import com.mercury.backend.library.domain.Library;
import com.mercury.backend.library.domain.LibrarySource;
import com.mercury.backend.library.domain.LibraryStatus;
import com.mercury.backend.library.domain.LibraryType;

/* [8.2] 관리자 도서관 목록 한 줄 (API-ADM-05). 숨긴 도서관도 나와서 active 칸이 있어요 */
public record AdminLibraryItemResponse(
        Long id,
        String name,
        LibraryType libraryType,
        LibrarySource source,      // SEOUL / D4L / MANUAL
        String districtName,
        String address,
        LibraryStatus status,
        boolean active,            // false = 숨김
        boolean hoursParseOk,      // false = 운영시간 해석 실패 → 관리자가 직접 입력(ADM-09)
        boolean hoursManual,       // true = 관리자가 직접 넣은 운영시간 (수집이 안 덮어씀)
        OffsetDateTime updatedAt) {

    public static AdminLibraryItemResponse from(Library l) {
        return new AdminLibraryItemResponse(l.getId(), l.getName(), l.getLibraryType(), l.getSource(),
                l.getDistrict().getName(), l.getAddress(), l.getStatus(), l.isActive(), l.isHoursParseOk(),
                l.isHoursManual(), l.getUpdatedAt().atZone(TimeConfig.SEOUL).toOffsetDateTime());
    }
}
