package com.mercury.backend.book.dto;

import java.time.LocalDate;
import java.util.List;

import com.mercury.backend.library.domain.LendingType;

/*
 * [6.5] API-BOOK-05 소장 도서관 응답 data (API 목록 v2 2-5)
 * status: OK / TIMEOUT(8초 넘음) / SERVICE_LIMIT(정보나루 오늘 몫 다 씀) / ERROR(정보나루 오류)
 * OK가 아니면 저장된 예전 결과가 있을 때 checkedAt = 그 날짜, libraries = 그 목록. 없으면 null, [] ([11/23] 결정)
 */
public record HoldingResponse(
        HoldingStatus status,
        LocalDate checkedAt,
        List<String> editions,
        List<Library> libraries) {

    public enum HoldingStatus {
        OK, TIMEOUT, SERVICE_LIMIT, ERROR
    }

    /*
     * 소장 도서관 한 곳
     * openAtChosenTime·visitable은 마법사(AI 추천)에서 올 때 쓰는 값이라 7.1에서 채워요. 지금은 null·false
     */
    public record Library(
            Long id,
            String name,
            String districtCode,
            String districtName,
            Double distanceKm,          // 위치를 보냈을 때만, 소수 첫째 자리
            LendingType lendingType,    // 국립중앙 = IN_LIBRARY_ONLY (관내 열람만)
            Boolean openNow,            // 운영시간을 못 읽은 도서관은 null
            Boolean openAtChosenTime,
            boolean visitable,
            boolean favorite,
            String homepageUrl) {
    }
}
