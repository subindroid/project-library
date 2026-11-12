package com.mercury.backend.library.dto;

import java.util.List;

import com.mercury.backend.library.domain.LibraryType;

/*
 * API-LIB-01·02 요청 값 (주소 뒤 ?keyword=정독&days=SAT,SUN ... 를 스프링이 이 상자에 담아 줌)
 * 전부 선택이라 안 보내면 null. 검사(형식·범위)는 LibrarySearchFilter.from()이 함
 *
 * 예) /api/libraries?days=SAT,SUN&from=18:00&to=20:00&quick=OPEN_NOW&lat=37.57&lng=126.98&radiusKm=2
 */
public record LibrarySearchCondition(
        String keyword,              // 이름 일부 (1~50자)
        String district,             // 구 코드 "0017"
        List<String> days,           // "SAT,SUN" → ["SAT", "SUN"]
        String from,                 // "18:00"
        String to,                   // "20:00" ("24:00"도 됨)
        List<Quick> quick,           // OPEN_NOW / NIGHT / WEEKEND (여러 개면 전부 만족)
        List<LibraryType> type,      // PUBLIC / SMALL / NATIONAL
        Double lat,                  // 내 위치 위도
        Double lng,                  // 내 위치 경도
        Double radiusKm,             // 내 위치에서 이 거리 안만
        Sort sort,                   // DISTANCE / NAME
        Integer page,                // 0부터
        Integer size                 // 0이면 totalCount만
) {

    // 시간 묶음 필터
    public enum Quick {
        OPEN_NOW,   // 지금 운영 중
        NIGHT,      // 평일 중 하루라도 21:00 넘어서 닫음
        WEEKEND     // 토·일 중 하루라도 운영
    }

    public enum Sort {
        DISTANCE, NAME
    }
}