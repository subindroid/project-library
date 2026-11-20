package com.mercury.backend.book.dto;

/* 순위 반영 결과 (수집 기록 detail에 씀) */
public record PopularitySyncResult(int savedRows, int newBooks, int filledBooks, int deletedOld) {
}