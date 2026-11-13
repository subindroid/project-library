package com.mercury.backend.member.domain;

/* 성별. ALL은 인기 순위(book_popularity)에서만 씀 
  -> 가입 때는 서버가 ALL을 막음 */
public enum Gender {
    FEMALE, MALE, ALL   // 여, 남, 전체
}