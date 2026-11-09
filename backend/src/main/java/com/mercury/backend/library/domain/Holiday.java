package com.mercury.backend.library.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/* holiday: 공휴일 (ERD v8 4-23). '지금 운영 중' 계산에 씀 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Holiday {

    @Id
    private LocalDate holidayDate; // 날짜 자체가 기본 키 (같은 날 두 줄 없음)

    private String name;

    private LocalDateTime collectedAt;
}
