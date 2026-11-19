package com.mercury.backend.external.seoul;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/*
 * 응답 한 번(최대 1,000줄). 모양:
 * { "SeoulSmallLibraryInfo": { "list_total_count": 1157, "RESULT": {"CODE": "INFO-000", ...}, "row": [ ... ] } }
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SeoulLibraryPage(
        @JsonProperty("list_total_count") int totalCount,
        @JsonProperty("RESULT") Result result,
        @JsonProperty("row") List<SeoulLibraryRow> rows
) {
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Result(@JsonProperty("CODE") String code, @JsonProperty("MESSAGE") String message) {
    }
}