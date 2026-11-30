package com.mercury.backend.external.kakao;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/*
 * [8.2] 카카오 로컬 주소 검색 결과 한 줄 (documents[] 안)
 * 카카오 칸 이름(address_name, x, y, road_address)은 external/ 안에서만 써요 (작업 가이드 규칙)
 * x = 경도(lng), y = 위도(lat). 숫자가 아니라 글자로 와요 ("126.9084")
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record KakaoAddressDoc(
        @JsonProperty("address_name") String addressName,
        @JsonProperty("x") String x,
        @JsonProperty("y") String y,
        @JsonProperty("road_address") RoadAddress roadAddress) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RoadAddress(@JsonProperty("address_name") String addressName) {}

    /* 도로명 주소가 있으면 그것, 없으면 null */
    public String roadAddressName() {
        return roadAddress == null ? null : roadAddress.addressName();
    }
}
