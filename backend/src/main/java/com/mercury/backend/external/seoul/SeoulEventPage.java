package com.mercury.backend.external.seoul;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/* [6.1] 문화행사 응답 한 번(최대 1,000줄). 모양은 도서관과 같고 줄 모양만 달라요 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SeoulEventPage(
        @JsonProperty("list_total_count") int totalCount,
        @JsonProperty("RESULT") SeoulLibraryPage.Result result,
        @JsonProperty("row") List<SeoulEventRow> rows
) {
}