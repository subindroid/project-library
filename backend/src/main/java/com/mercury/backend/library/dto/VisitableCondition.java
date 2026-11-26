package com.mercury.backend.library.dto;

import java.util.List;

/*
 * [7.1] API-LIB-04 요청 값 (주소 뒤 ?days=WEEKDAY,SAT&slots=EVENING&lat=37.57&lng=126.98 또는 &districts=0011,0012)
 * "WEEKDAY,SAT"을 스프링이 ["WEEKDAY", "SAT"]로 나눠 담아요 (LibrarySearchCondition과 같은 방법)
 */
public record VisitableCondition(
        List<String> days,          // WEEKDAY / SAT / SUN
        List<String> slots,         // MORNING / AFTERNOON / EVENING
        Double lat,                 // 위치 허용이면 lat·lng 둘 다
        Double lng,
        List<String> districts      // 위치 거부·못 받음이면 고른 구 코드 (최대 3개)
) {
}