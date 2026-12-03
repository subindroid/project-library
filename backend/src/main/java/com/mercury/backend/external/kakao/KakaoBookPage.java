package com.mercury.backend.external.kakao;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/*
 * [BOOK-06] 카카오 책 검색 응답 한 쪽 = 책 목록(documents) + meta
 * (docs/data-samples/kakao/book_search_mosun_total230.json, book_search_empty_total0.json)
 *   "meta": { "is_end": false, "pageable_count": 35, "total_count": 35 }
 * 카카오 이름(is_end, pageable_count)은 이 external 폴더 안에서만 써요. 밖으로는 end()·pageableCount()로
 */
@JsonIgnoreProperties(ignoreUnknown = true)          // price·url처럼 안 쓰는 칸은 무시
public record KakaoBookPage(
        @JsonProperty("documents") List<KakaoBookDoc> documents,
        @JsonProperty("meta") Meta meta
) {
    /* 책 목록. 칸이 없으면 빈 목록 (null을 돌려주지 않게) */
    public List<KakaoBookDoc> docs() {
        return documents == null ? List.of() : documents;
    }

    /* 카카오가 보여 줄 수 있는 책 수 (같은 책을 뺀 수). meta가 없으면 0 */
    public int pageableCount() {
        return meta == null || meta.pageableCount() == null ? 0 : meta.pageableCount();
    }

    /* 이번 쪽이 마지막인가. meta가 없으면 마지막으로 봐요 (더 보기를 안 띄우는 쪽이 안전) */
    public boolean end() {
        return meta == null || meta.end() == null || meta.end();
    }

    /* Integer·Boolean(큰 글자): 칸이 없을 때 null이 될 수 있게 (int·boolean은 null을 못 담아요) */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Meta(
            @JsonProperty("total_count") Integer totalCount,
            @JsonProperty("pageable_count") Integer pageableCount,
            @JsonProperty("is_end") Boolean end
    ) {
    }
}
