package com.mercury.backend.external.d4l;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/*
 * [6.5] 정보나루 srchDtlList(책 상세) 한 권 (docs/data-samples/d4l/srchDtlList_ok.json)
 * 외부 칸 이름은 이 파일에서만 써요. 표지(bookImageURL)는 안 씀 (표지는 카카오만, 규칙 B 표)
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record D4lBookDetail(
        @JsonProperty("bookname") String title,                 // "모순 :양귀자 장편소설 "
        @JsonProperty("authors") String authors,                // "지은이: 양귀자"
        @JsonProperty("publisher") String publisher,
        @JsonProperty("publication_year") String publicationYear,   // "2013" (규칙 B3: 출판연도는 이 값만)
        @JsonProperty("class_no") String classNo,               // "813.62"
        @JsonProperty("class_nm") String className,             // "문학 > 한국문학 > 소설"
        @JsonProperty("description") String description         // 책 소개 (있으면 카카오 소개 대신, 규칙 B5)
) {
}