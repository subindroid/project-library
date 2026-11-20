package com.mercury.backend.book.domain;

/* book.info_source·description_source: 정보를 어디서 받았나 */
public enum BookSource {
    KAKAO,   // 카카오 책 검색 (기본, 표지가 있음)
    D4L      // 정보나루 (카카오에서 못 찾았을 때, 규칙 P4)
}