package com.mercury.backend.external.seoul;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/*
 * [6.1] 서울시 문화행사 정보(culturalEventInfo) 한 줄 (docs/data-samples/seoul/culturalEventInfo_ok.json)
 * 외부 칸 이름은 이 파일에서만. 전부 문자열로 와요(날짜 "2026-12-24 00:00:00.0", 좌표 "37.55…")
 * ⚠️ 도서관 API와 반대로 LAT이 위도, LOT이 경도 (규칙 E11)
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SeoulEventRow(
        @JsonProperty("TITLE") String title,
        @JsonProperty("PLACE") String place,
        @JsonProperty("ORG_NAME") String orgName,          // 키워드 검사에만 씀 (저장 안 함)
        @JsonProperty("CODENAME") String category,         // 분류 "교육/체험"
        @JsonProperty("STRTDATE") String startDate,
        @JsonProperty("END_DATE") String endDate,
        @JsonProperty("PRO_TIME") String timeText,         // 시간 원문, 파싱 안 함 (E10)
        @JsonProperty("USE_TRGT") String target,           // 대상 원문
        @JsonProperty("USE_FEE") String fee,               // 요금 문구
        @JsonProperty("IS_FREE") String isFree,            // "무료" / "유료" / 그 밖
        @JsonProperty("PROGRAM") String program,           // 행사 안내 글
        @JsonProperty("ORG_LINK") String orgLink,
        @JsonProperty("MAIN_IMG") String mainImage,
        @JsonProperty("HMPG_ADDR") String homepage,        // 문화포털 상세 주소. 여기 cultcode= 숫자가 중복 키 (E7)
        @JsonProperty("LAT") String lat,                   // 위도
        @JsonProperty("LOT") String lng                    // 경도
) {
}