package com.mercury.backend.library.domain;

import java.time.LocalTime;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/*
 * library_hours: 요일별 운영 구간 (ERD v8 4-7)
 * weekday 1=월 ~ 7=일, period = 그날 몇 번째 구간, 24:00은 23:59:59
 * 다시 파싱할 때는 그 도서관 줄을 지우고 새로 넣어요
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LibraryHours {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "library_id")
    private Library library; // 어느 도서관의 운영시간인지

    @JdbcTypeCode(SqlTypes.TINYINT)   // DB 칸이 TINYINT라서 (없으면 validate가 INTEGER를 기대해 실패)
    private Integer weekday; // 1=월 ~ 7=일 (파서 HoursSlot.weekday와 같은 번호)

    @JdbcTypeCode(SqlTypes.TINYINT)
    private Integer period;

    private LocalTime openTime;

    private LocalTime closeTime; // 24:00은 23:59:59

    public LibraryHours(Library library, int weekday, int period, LocalTime openTime, LocalTime closeTime) {
        this.library = library;
        this.weekday = weekday;
        this.period = period;
        this.openTime = openTime;
        this.closeTime = closeTime;
    }
}
