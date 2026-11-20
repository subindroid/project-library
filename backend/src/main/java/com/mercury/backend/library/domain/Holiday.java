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

    /* [6.4] 공휴일 수집이 넣는 한 줄 (규칙 H4: 이름이 비면 "공휴일", 50자까지) */
    public static Holiday of(LocalDate date, String name, LocalDateTime now) {
        Holiday h = new Holiday();
        h.holidayDate = date;
        String n = (name == null || name.isBlank()) ? "공휴일" : name.strip();
        h.name = n.length() > 50 ? n.substring(0, 50) : n;
        h.collectedAt = now;
        return h;
    }
}
