package com.mercury.backend.book.domain;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/*
 * [6.5] holding_fetch: 소장 조회 한 번 (ERD 4-14, 규칙 C2·C4·C9)
 * (ISBN, 출처)마다 한 줄만 (UQ). 다시 조회하면 지우고 새로 넣어요
 * fetched_at이 오늘이면 캐시로 씀, 7일 지나면 새벽 03:00에 지움
 * 결과 도서관은 holding_library (이 줄을 지우면 DB가 같이 지움, ON DELETE CASCADE)
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class HoldingFetch {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(columnDefinition = "CHAR(13)")
    private String isbn13;          // 대표 책 또는 다른 판 (FK 아님)

    @Enumerated(EnumType.STRING)
    private HoldingSource source;

    private LocalDateTime fetchedAt;

    public static HoldingFetch of(String isbn13, HoldingSource source, LocalDateTime now) {
        HoldingFetch f = new HoldingFetch();
        f.isbn13 = isbn13;
        f.source = source;
        f.fetchedAt = now;
        return f;
    }
}
