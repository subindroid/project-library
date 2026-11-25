package com.mercury.backend.external.d4l;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/*
 * 정보나루 hotTrend(대출 급상승) 책 한 권 (docs/data-samples/d4l/hotTrend_ok.json)
 * 저자가 "홍민정 동화 ;김재희 그림"처럼 ;로 나뉘어 와요
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record D4lTrendDoc(
        @JsonProperty("no") Integer no,
        @JsonProperty("baseWeekRank") Integer baseWeekRank,     // 이번 주 순위 → ranking (P8)
        @JsonProperty("bookname") String title,
        @JsonProperty("authors") String authors,
        @JsonProperty("publisher") String publisher,
        @JsonProperty("publication_year") String publicationYear,
        @JsonProperty("isbn13") String isbn13,
        @JsonProperty("class_no") String classNo,
        @JsonProperty("class_nm") String className              // [6.5] KDC 이름
) {
}