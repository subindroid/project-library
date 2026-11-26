package com.mercury.backend.library.dto;

import java.util.List;

/*
 * [7.1] API-LIB-04 응답 data { basis, libraries } (API 목록 v2 LIB-04)
 * basis = LOCATION(내 위치에서 가까운 5곳) / DISTRICT(고른 구의 맞는 도서관 전부, 이름순)
 */
public record VisitableLibrariesResponse(Basis basis, List<Item> libraries) {

    public enum Basis {
        LOCATION, DISTRICT
    }

    /*
     * 도서관 한 곳
     * distanceKm  = LOCATION일 때만 (소수 첫째 자리), DISTRICT면 null
     * matchedSlots = 고른 짝 중 맞은 것 ["WEEKDAY_EVENING"] (화면 배지 "평일 저녁")
     * todayHours  = 오늘 운영시간 글자 (오늘 쉬면 null). LIB-01과 같은 글자
     */
    public record Item(Long id, String name, String districtName, Double distanceKm, List<String> matchedSlots,
            String todayHours) {
    }
}