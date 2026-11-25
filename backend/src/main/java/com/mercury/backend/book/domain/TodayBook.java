package com.mercury.backend.book.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/*
 * [6.6] today_book: 오늘의 책 (ERD v9 4-24, BOOK-07 요구사항 / API-BOOK-06)
 * 날짜 하나 = 한 줄. 기본 키가 날짜(pick_date)라서 같은 날 두 줄은 DB가 막아요
 * → 두 사람이 동시에 "오늘 줄이 없네, 뽑자" 해도 한 줄만 남아요 (API v2 BOOK-06)
 * 관리자가 바꾸기(ADM-08, 선택)는 아직 없어서 updated_by·updated_at 칸도 없어요 (ERD 9장 선택 기능)
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TodayBook {

    @Id
    private LocalDate pickDate;          // 날짜 (기본 키). 번호를 DB가 붙이는 게 아니라 우리가 넣어요

    @Column(columnDefinition = "CHAR(13)")
    private String isbn13;               // 뽑은 책 (FK → book)

    private LocalDateTime createdAt;     // 뽑은 시각

    public static TodayBook of(LocalDate pickDate, String isbn13, LocalDateTime now) {
        TodayBook t = new TodayBook();
        t.pickDate = pickDate;
        t.isbn13 = isbn13;
        t.createdAt = now;
        return t;
    }
}
