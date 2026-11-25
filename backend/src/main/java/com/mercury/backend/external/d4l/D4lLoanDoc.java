package com.mercury.backend.external.d4l;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/*
 * 정보나루 loanItemSrch(인기대출) 책 한 권 (docs/data-samples/d4l/loanItemSrch_ok.json)
 * 외부 칸 이름(bookname, class_no 등)은 이 파일에서만 써요.
 * ranking·loan_count는 숫자인데 문자열("1", "108")로 와요 → 숫자로 바꾸는 건 sync 쪽(P6)
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record D4lLoanDoc(
        @JsonProperty("no") Integer no,                         // 응답 안 순서 1, 2, 3… (겹치지 않음) → seq
        @JsonProperty("ranking") String ranking,                // 순위 "1" (대출 수가 같으면 같은 순위)
        @JsonProperty("bookname") String title,                 // "절창 :구병모 장편소설 "
        @JsonProperty("authors") String authors,                // "지은이: 구병모"
        @JsonProperty("publisher") String publisher,
        @JsonProperty("publication_year") String publicationYear,
        @JsonProperty("isbn13") String isbn13,
        @JsonProperty("class_no") String classNo,               // KDC "813.7", 빈칸도 있음
        @JsonProperty("class_nm") String className,             // [6.5] KDC 이름 "문학 > 한국문학 > 소설"
        @JsonProperty("loan_count") String loanCount            // "108"
) {
}