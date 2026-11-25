package com.mercury.backend.book.domain;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/*
 * [6.5] book_edition: 같은 책의 다른 판 (ERD 4-11, 규칙 B9)
 * 대표 책(isbn13) 하나에 다른 판은 최대 1개만 넣어요 (판 최대 2개 = 대표 + 1, 서버가 지킴)
 * edition_isbn13은 FK가 아니라서 book 표에 없는 ISBN이어도 돼요 (소장 조회에만 씀)
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class BookEdition {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(columnDefinition = "CHAR(13)")
    private String isbn13;            // 대표 책

    @Column(columnDefinition = "CHAR(13)")
    private String editionIsbn13;     // 다른 판

    private LocalDateTime createdAt;

    public static BookEdition of(String isbn13, String editionIsbn13, LocalDateTime now) {
        BookEdition e = new BookEdition();
        e.isbn13 = isbn13;
        e.editionIsbn13 = editionIsbn13;
        e.createdAt = now;
        return e;
    }
}
