package com.mercury.backend.external.seoul;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/*
 * 서울 도서관 API 응답의 row 한 줄 (API 조사 v4 1장).
 * 외부 칸 이름(LBRRY_SEQ_NO 등)은 이 파일에서만 써요. 밖에서는 seqNo 같은 우리 이름으로 꺼내요.
 * 숫자도 전부 문자열로 와요("2413", "37.52"). 바꾸는 건 수집(sync) 쪽에서.
 * 대문자이름은 서울 API가 보내는 JSON의 키, 그 값을 꺼내 자바 변수에 넣음. 
*/
@JsonIgnoreProperties(ignoreUnknown = true) // JSON -> 자바 객체 매핑. 
public record SeoulLibraryRow(
        @JsonProperty("LBRRY_SEQ_NO") String seqNo,          // 일련번호 → library_code_link.source_code (연결 키)
        @JsonProperty("LBRRY_NAME") String name,             // 이름 → ext_name (비교만)
        @JsonProperty("GU_CODE") String districtCode,        // 구 코드 "0008"
        @JsonProperty("CODE_VALUE") String districtName,     // 구 이름
        @JsonProperty("ADRES") String address,               // 주소 → ext_address (비교만)
        @JsonProperty("TEL_NO") String phone,
        @JsonProperty("HMPG_URL") String homepageUrl,
        @JsonProperty("OP_TIME") String hoursRaw,            // 운영시간 원문 → HoursParser
        @JsonProperty("FDRM_CLOSE_DATE") String closedRaw,   // 휴관일 원문 → ClosedDayParser
        @JsonProperty("LBRRY_SE_NAME") String typeName,      // "공공도서관" / "작은도서관"
        @JsonProperty("XCNTS") String lat,                   // 이름과 반대로 위도(37.x)
        @JsonProperty("YDNTS") String lng                    // 경도(127.x)
) {
}