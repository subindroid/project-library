package com.mercury.backend.sync.collector;

/* 순위에 나온 책 한 권의 정보나루 값 (정리 끝난 것). 처음 보는 책이면 카카오로 찾고, 못 찾으면 이 값으로 저장 */
/* [6.5] className(KDC 이름) 추가 */
record BookCandidate(String isbn13, String title, String author, String publisher, Integer pubYear, String classNo,
        String className) {
}