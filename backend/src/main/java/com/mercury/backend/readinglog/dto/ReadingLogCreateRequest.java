package com.mercury.backend.readinglog.dto;

/*
 * [6.6] API-LOG-02 요청 { "isbn13": "9788936434120", "rating": 5, "review": "..." }
 * rating을 int가 아니라 Integer로 받는 이유: 안 보냈을 때 0이 아니라 null이 돼서 "안 보냄"을 알 수 있어요
 * 값 검사는 서비스(ReadingLogRules)가 해요. readDate는 받지 않아요 ([11/4] 읽은 날짜 = 저장한 시각)
 */
public record ReadingLogCreateRequest(String isbn13, Integer rating, String review) {
}