package com.mercury.backend.library.dto;

import java.math.BigDecimal;
import java.util.List;

import com.mercury.backend.library.domain.LibraryStatus;
import com.mercury.backend.library.domain.LibraryType;

/*
 * [5.2b] 수집(sync)이 점검·정리를 끝내고 library 패키지에 넘기는 도서관 한 줄 (우리 이름)
 * 서울 칸 이름(LBRRY_NAME 등)은 external/seoul 안에만 있고, 여기엔 정리된 값만 있어요
 *  - 빈 값은 이미 null (R5), 홈페이지는 http:// 붙임 (R9), 좌표가 서울 밖이면 null (R3)
 *  - hours·closed*: 파싱 결과 (R7·R8). 휴관중이면 hours는 빈 목록, hoursParseOk = false
 */
public record CollectedLibrary(
        String seqNo,
        String name,
        String address,
        String districtCode,
        String phone,
        String homepageUrl,
        String hoursRaw,
        String closedRaw,
        LibraryType libraryType,
        LibraryStatus status,
        BigDecimal lat,
        BigDecimal lng,
        boolean hoursParseOk,
        String hoursFailMemo,
        List<HoursData> hours,
        String closedWeekdays,
        Boolean closedOnHoliday,
        String closedNthRule) {
}