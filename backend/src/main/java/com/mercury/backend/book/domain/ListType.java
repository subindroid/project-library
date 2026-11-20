package com.mercury.backend.book.domain;

/* book_popularity.list_type */
public enum ListType {
    POPULAR,    // 인기대출 (서울, 최근 30일, 연령 6 × 성별 3)
    TRENDING    // 대출 급상승 (전국, 하루 최대 5권)
}