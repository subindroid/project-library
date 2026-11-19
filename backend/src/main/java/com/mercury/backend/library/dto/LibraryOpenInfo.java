package com.mercury.backend.library.dto;

/* 도서관 하나의 "지금 운영 중"·"오늘 운영시간" (즐겨찾기 목록처럼 다른 패키지가 도서관 몇 곳만 물어볼 때) */
public record LibraryOpenInfo(Boolean openNow, String todayHours) {
}