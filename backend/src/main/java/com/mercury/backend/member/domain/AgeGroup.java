package com.mercury.backend.member.domain;

/* 연령대. ALL은 인기 순위(book_popularity)에서만 씀 → 가입 때는 서버가 ALL을 막음 */
public enum AgeGroup {
    TEENS,         // 10대
    TWENTIES,      // 20대
    THIRTIES,      // 30대
    FORTIES,       // 40대
    FIFTIES_PLUS,  // 50대 이상 (enum 이름은 숫자로 시작 못 함)
    ALL
}