package com.mercury.backend.library.dto;

import java.math.BigDecimal;
import java.util.List;

/*
 * API-LIB-02 지도 마커 하나 = 좌표 하나 (API 초안 2장)
 * 좌표가 똑같은 도서관(같은 건물)은 마커 하나로 묶음 → count가 2 이상
 */
public record LibraryMarkerResponse(BigDecimal lat, BigDecimal lng, int count, List<MarkerLibrary> libraries) {

    /* 마커를 눌렀을 때 보여 줄 도서관 */
    public record MarkerLibrary(Long id, String name, Boolean openNow) {
    }
}