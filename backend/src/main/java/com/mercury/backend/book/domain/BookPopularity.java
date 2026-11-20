package com.mercury.backend.book.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.mercury.backend.member.domain.AgeGroup;
import com.mercury.backend.member.domain.Gender;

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
 * book_popularity: 인기대출·급상승 순위 한 줄 (ERD v9 4-13)
 * 한 묶음 = (list_type, base_date, age_group, gender). 그 안에서 seq로 줄을 나눔 (UQ)
 * age_group·gender는 회원 enum을 그대로 씀(값이 같아서 회원 연령대로 바로 찾음). 전체는 ALL
 * 책은 isbn13 글자로만 들고 있어요(조회 화면은 6.5·6.9에서)
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class BookPopularity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    private ListType listType;

    private LocalDate baseDate;          // 인기대출 = endDt(어제), 급상승 = 응답 date

    private LocalDate periodStart;       // 인기대출 startDt, 급상승은 null

    @Enumerated(EnumType.STRING)
    private AgeGroup ageGroup;

    @Enumerated(EnumType.STRING)
    private Gender gender;

    @JdbcTypeCode(SqlTypes.SMALLINT)
    private int seq;                     // 응답 안 순서 (겹치지 않음)

    private int ranking;                 // 화면 표시용 순위 (같은 순위 있음)

    @Column(columnDefinition = "CHAR(13)")
    private String isbn13;

    private Integer loanCount;           // 인기대출만

    private LocalDateTime collectedAt;

    public static BookPopularity of(ListType listType, LocalDate baseDate, LocalDate periodStart, AgeGroup ageGroup,
            Gender gender, int seq, int ranking, String isbn13, Integer loanCount, LocalDateTime now) {
        BookPopularity p = new BookPopularity();
        p.listType = listType;
        p.baseDate = baseDate;
        p.periodStart = periodStart;
        p.ageGroup = ageGroup;
        p.gender = gender;
        p.seq = seq;
        p.ranking = ranking;
        p.isbn13 = isbn13;
        p.loanCount = loanCount;
        p.collectedAt = now;
        return p;
    }
}