package com.mercury.backend.usage.domain;

/*
 * [6.5] api_usage_daily.api_name: 외부 API·용도 이름 (ERD 4-21, API 목록 4장)
 * 6.5에서는 NARU_DETAIL(책 상세)·NARU_HOLDING(소장)·NLK(국립중앙)만 세요. 나머지는 7.4에서
 */
public enum ApiName {
    NARU_HOLDING,   // 정보나루 libSrchByBook (소장 버튼)
    NARU_DETAIL,    // 정보나루 srchDtlList (책 상세 처음 열 때)
    NARU_BATCH,     // 정보나루 새벽 수집
    NARU_SPARE,     // 정보나루 재시도·수동 실행
    NLK,            // 국립중앙도서관
    KAKAO_BOOK,
    KAKAO_LOCAL,
    AI,
    MODERATION,
    HOLIDAY,
    SEOUL
}