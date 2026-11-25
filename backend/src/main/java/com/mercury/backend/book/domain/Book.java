package com.mercury.backend.book.domain;

import java.time.LocalDateTime;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/*
 * book: 책 (ERD v9 4-10). 기본 키 = ISBN 13자리
 * 6.4에서는 인기·급상승에 처음 나온 책을 넣을 때만 써요. 책 상세(카카오·정보나루 보강)는 6.5에서 여기에 더해요
 * [6.5] class_name(KDC 이름) 칸 추가 (ERD v10)
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Book {

    @Id
    @Column(columnDefinition = "CHAR(13)")
    private String isbn13;

    private String title;

    private String author;            // 여러 명이면 "A, B" (규칙 B2)

    private String publisher;

    @JdbcTypeCode(SqlTypes.SMALLINT)
    private Integer pubYear;          // 출판연도는 정보나루 값만 (규칙 B3)

    private String coverUrl;          // 표지는 카카오만

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    private BookSource descriptionSource;

    private String classNo;           // KDC "813.7"

    private String className;         // [6.5] KDC 이름 "문학 > 한국문학 > 소설" (정보나루 class_nm)

    @Column(columnDefinition = "CHAR(1)")
    private String kdcMain;           // KDC 첫 글자 "8" (규칙 B7)

    @Enumerated(EnumType.STRING)
    private BookSource infoSource;

    private LocalDateTime kakaoFetchedAt;

    private LocalDateTime d4lFetchedAt;

    private LocalDateTime editionsFetchedAt;

    private LocalDateTime createdAt;

    /* 카카오에서 찾은 책 (P4). 출판연도·KDC는 정보나루 순위 응답 값 */
    public static Book fromKakao(String isbn13, String title, String author, String publisher, String coverUrl,
            String description, Integer pubYear, String classNo, String className, LocalDateTime now) {
        Book b = base(isbn13, title, author, publisher, pubYear, classNo, className, now);
        b.coverUrl = cut(coverUrl, 500);
        b.description = description;
        b.descriptionSource = description == null ? null : BookSource.KAKAO;
        b.infoSource = BookSource.KAKAO;
        b.kakaoFetchedAt = now;
        return b;
    }

    /* 카카오에서 못 찾은 책: 정보나루 값으로 (P4). 표지는 비움 */
    public static Book fromD4l(String isbn13, String title, String author, String publisher, Integer pubYear,
            String classNo, String className, LocalDateTime now) {
        Book b = base(isbn13, title, author, publisher, pubYear, classNo, className, now);
        b.infoSource = BookSource.D4L;
        return b;
    }

    private static Book base(String isbn13, String title, String author, String publisher, Integer pubYear,
            String classNo, String className, LocalDateTime now) {
        Book b = new Book();
        b.isbn13 = isbn13;
        b.title = cut(title, 300);
        b.author = cut(author, 300);
        b.publisher = cut(publisher, 100);
        b.pubYear = pubYear;
        b.setClassNo(classNo);
        b.className = cut(className, 100);
        b.createdAt = now;
        return b;
    }

    /* P5: 이미 있는 책은 비어 있는 칸만 채움 (KDC·출판연도, [6.5] KDC 이름). 바뀌었으면 true */
    public boolean fillMissing(Integer pubYear, String classNo, String className) {
        boolean changed = false;
        if (this.pubYear == null && pubYear != null) {
            this.pubYear = pubYear;
            changed = true;
        }
        if (this.classNo == null && classNo != null) {
            setClassNo(classNo);
            changed = true;
        }
        if (this.className == null && className != null) {      // [6.5] 이미 있던 책도 다음 수집 때 이름이 채워짐
            this.className = cut(className, 100);
            changed = true;
        }
        return changed;
    }

    /*
     * [6.5] 정보나루 책 상세(srchDtlList)로 보강 (규칙 B3·B5·B7). 한 번만 (d4l_fetched_at이 채워짐)
     * - 출판연도·KDC·KDC 이름: 비어 있을 때만 채움 (인기 수집이 넣어 둔 값은 그대로)
     * - 소개: 정보나루 소개가 있으면 그걸로 바꿔 끼움(D4L), 없으면 카카오 소개 그대로
     */
    public void applyD4lDetail(Integer pubYear, String classNo, String className, String description,
            LocalDateTime now) {
        fillMissing(pubYear, classNo, className);
        if (description != null && !description.isBlank()) {
            this.description = description.strip();
            this.descriptionSource = BookSource.D4L;
        }
        this.d4lFetchedAt = now;
    }

    /* [6.5] 정보나루에 없는 책(isbnMpngErr): 다시 부르지 않게 시각만 남김 (규칙 B6) */
    public void markD4lChecked(LocalDateTime now) {
        this.d4lFetchedAt = now;
    }

    /* [6.5] 다른 판을 찾아봤음 (찾았든 못 찾았든, 규칙 B9) */
    public void markEditionsFetched(LocalDateTime now) {
        this.editionsFetchedAt = now;
    }

    private void setClassNo(String classNo) {
        this.classNo = cut(classNo, 20);
        char first = classNo == null || classNo.isEmpty() ? ' ' : classNo.charAt(0);
        this.kdcMain = Character.isDigit(first) ? String.valueOf(first) : null;   // "813.7" → "8"
    }

    private static String cut(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }
}