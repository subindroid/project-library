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