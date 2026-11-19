package com.mercury.backend.member.dto;

import java.time.OffsetDateTime;

import com.mercury.backend.global.config.TimeConfig;
import com.mercury.backend.library.domain.Library;
import com.mercury.backend.library.domain.LibraryStatus;
import com.mercury.backend.library.domain.LibraryType;
import com.mercury.backend.library.dto.LibraryOpenInfo;
import com.mercury.backend.member.domain.FavoriteLibrary;

/*
 * API-FAV-01 즐겨찾기 목록 한 줄
 * active = false(숨김·수집에서 사라짐)인 도서관도 목록에 남김 → 화면은 "운영 정보 없음" (API 초안 2장)
 *   그때 openNow·todayHours는 null
 */
public record FavoriteLibraryResponse(
        Long libraryId,
        String name,
        String districtName,
        String address,
        LibraryType libraryType,
        LibraryStatus status,          // CLOSED_TEMP면 "현재 휴관중"
        boolean active,
        Boolean openNow,               // true / false / null(모름·숨김)
        String todayHours,             // "09:00~18:00", 오늘 쉬거나 모르면 null
        OffsetDateTime favoritedAt) {  // 즐겨찾기한 시각, +09:00

    public static FavoriteLibraryResponse of(FavoriteLibrary favorite, LibraryOpenInfo open) {
        Library library = favorite.getLibrary();
        return new FavoriteLibraryResponse(
                library.getId(),
                library.getName(),
                library.getDistrict().getName(),
                library.getAddress(),
                library.getLibraryType(),
                library.getStatus(),
                library.isActive(),
                open == null ? null : open.openNow(),
                open == null ? null : open.todayHours(),
                favorite.getCreatedAt().atZone(TimeConfig.SEOUL).toOffsetDateTime());
    }
}