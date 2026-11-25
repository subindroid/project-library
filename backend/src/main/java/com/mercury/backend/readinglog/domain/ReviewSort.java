package com.mercury.backend.readinglog.domain;

/*
 * [6.6] API-BOOK-04 리뷰 전체 정렬 (?sort=...)
 * LATEST 최신순(기본) / RATING_HIGH 별점 높은 순 / RATING_LOW 별점 낮은 순
 * 별점이 같으면 최신순. 어느 정렬이든 내 리뷰는 맨 위에 한 번 (API v2)
 * 이상한 값(sort=ABC)은 GlobalExceptionHandler가 400 INVALID_INPUT으로 바꿔 줘요
 */
public enum ReviewSort {
    LATEST, RATING_HIGH, RATING_LOW
}
