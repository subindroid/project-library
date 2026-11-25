package com.mercury.backend.external.kakao;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/*
 * 카카오 책 검색 결과 한 권 (docs/data-samples/kakao/book_search_isbn_total1.json)
 * isbn은 "8998441012 9788998441012"처럼 10자리·13자리가 공백으로 같이 와요 (규칙 B1)
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record KakaoBookDoc(
        @JsonProperty("title") String title,
        @JsonProperty("authors") List<String> authors,
        @JsonProperty("publisher") String publisher,
        @JsonProperty("thumbnail") String thumbnail,      // 표지 → book.cover_url
        @JsonProperty("contents") String contents,        // 소개 일부 → book.description (KAKAO)
        @JsonProperty("isbn") String isbn
) {
    /*
     * [6.5] 이 책의 13자리 ISBN (규칙 B1). 없으면 null
     * "8998441012 9788998441012" → 13자리. 13자리가 없고 10자리만 있으면 978 + 앞 9자리 + 검사 숫자로 바꿈
     * 전자책 코드(480D…)처럼 숫자가 아닌 건 버림
     */
    public String isbn13() {
        if (isbn == null) {
            return null;
        }
        String ten = null;
        for (String part : isbn.trim().split("\\s+")) {
            if (part.matches("97[89]\\d{10}")) {
                return part;
            }
            if (ten == null && part.matches("\\d{9}[\\dXx]")) {
                ten = part;
            }
        }
        return ten == null ? null : toIsbn13(ten);
    }

    /* ISBN-10 → ISBN-13: 978 + 앞 9자리 + 검사 숫자(자리마다 1·3을 번갈아 곱한 합으로 계산) */
    static String toIsbn13(String isbn10) {
        String body = "978" + isbn10.substring(0, 9);
        int sum = 0;
        for (int i = 0; i < 12; i++) {
            int digit = body.charAt(i) - '0';
            sum += (i % 2 == 0) ? digit : digit * 3;
        }
        int check = (10 - sum % 10) % 10;
        return body + check;
    }

    /* 이 결과가 찾던 13자리 ISBN의 책인가 */
    public boolean hasIsbn13(String isbn13) {
        if (isbn == null) {
            return false;
        }
        for (String part : isbn.trim().split("\\s+")) {
            if (part.equals(isbn13)) {
                return true;
            }
        }
        return false;
    }
}