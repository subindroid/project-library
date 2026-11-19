package com.mercury.backend.library.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

import com.mercury.backend.library.domain.Library;
import com.mercury.backend.library.domain.LibraryHours;
import com.mercury.backend.library.domain.LibraryStatus;
import com.mercury.backend.library.domain.LibraryType;

/*
 * API-LIB-01 목록 한 줄 (API 초안 2장 응답 예시 그대로)
 * 이름이 같은 도서관이 있어서 화면은 name 옆에 districtName을 같이 보여 줌
 */
public record LibrarySummaryResponse(
        Long id,
        String name,
        String districtName,
        String address,
        BigDecimal lat,
        BigDecimal lng,
        Double distanceKm,       // 내 위치가 없거나 도서관 좌표가 없으면 null. 소수 첫째 자리까지
        LibraryType libraryType,
        LibraryStatus status,
        Boolean openNow,         // true / false / null(모름)
        String todayHours,       // 오늘 운영시간 "09:00~18:00", 구간이 둘이면 "10:00~13:00, 14:00~18:00", 오늘 쉬거나 모르면 null
        boolean hoursParseOk
) {

    /** @param today 오늘 요일 1=월 ~ 7=일 */
    public static LibrarySummaryResponse of(Library library, List<LibraryHours> hours, Boolean openNow,
            Double distanceKm, int today) {
        return new LibrarySummaryResponse(
                library.getId(),
                library.getName(),
                library.getDistrict().getName(),
                library.getAddress(),
                library.getLat(),
                library.getLng(),
                distanceKm == null ? null : Math.round(distanceKm * 10) / 10.0,   // 1.4321 → 1.4
                library.getLibraryType(),
                library.getStatus(),
                openNow,
                library.isHoursParseOk() ? todayHours(hours, today) : null,
                library.isHoursParseOk());
    }

    /* 오늘 운영시간 글자. 즐겨찾기 목록도 같이 씀(LibraryQueryService.getOpenInfo) */
    public static String todayHours(List<LibraryHours> hours, int today) {
        String text = hours.stream()
                .filter(h -> h.getWeekday() == today)
                .map(h -> LibraryDetailResponse.format(h.getOpenTime()) + "~" + LibraryDetailResponse.format(h.getCloseTime()))
                .collect(Collectors.joining(", "));
        return text.isEmpty() ? null : text;
    }
}