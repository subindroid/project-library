package com.mercury.backend.book.dto;

import com.mercury.backend.book.domain.BookSource;

/* 처음 보는 책 한 권 (수집이 카카오·정보나루에서 모아 와서 넘김). source = 기본 정보를 어디서 받았나 */
public record NewBookData(String isbn13, String title, String author, String publisher, String coverUrl,
        String description, Integer pubYear, String classNo, String className, BookSource source) {   // [6.5] className
}