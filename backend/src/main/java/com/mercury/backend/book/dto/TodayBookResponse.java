package com.mercury.backend.book.dto;

import java.time.LocalDate;

import com.mercury.backend.book.domain.Book;

/*
 * [6.6] API-BOOK-06 오늘의 책 { date, isbn13, title, author, coverUrl }
 * date는 "2026-11-25" 모양 (LocalDate는 Jackson이 YYYY-MM-DD로 써요, API 0-4 날짜 규칙)
 * 화면: 호롱이 말풍선 "오늘은 『제목』 어때요?" → 누르면 S12 책 상세(/books/{isbn13})
 */
public record TodayBookResponse(LocalDate date, String isbn13, String title, String author, String coverUrl) {

    public static TodayBookResponse of(LocalDate date, Book book) {
        return new TodayBookResponse(date, book.getIsbn13(), book.getTitle(), book.getAuthor(), book.getCoverUrl());
    }
}
