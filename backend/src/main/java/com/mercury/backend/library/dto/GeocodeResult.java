package com.mercury.backend.library.dto;

import java.math.BigDecimal;

/*
 * [8.2] API-ADM-18 좌표 후보 한 줄 (카카오 칸 이름을 우리 이름으로 바꾼 것)
 * inSeoul = 우리 DB가 받는 서울 범위 안인가 (false면 저장하면 400)
 */
public record GeocodeResult(String address, String roadAddress, BigDecimal lat, BigDecimal lng, boolean inSeoul) {
}
