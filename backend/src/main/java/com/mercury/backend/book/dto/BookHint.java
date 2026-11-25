package com.mercury.backend.book.dto;

/* 순위 응답에 같이 온 출판연도·KDC·KDC 이름 (이미 있는 책의 빈칸 채우기용, 규칙 P5). [6.5] className 추가 */
public record BookHint(Integer pubYear, String classNo, String className) {
}