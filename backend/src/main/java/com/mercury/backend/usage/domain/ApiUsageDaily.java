package com.mercury.backend.usage.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;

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
 * [6.5] api_usage_daily: 외부 API 하루 호출 수 (ERD 4-21, NFR-10)
 * 한 줄 = (API 이름, 날짜). 줄 만들기·+1은 저장소의 INSERT … ON DUPLICATE KEY UPDATE 한 문장으로 해요
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ApiUsageDaily {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    private ApiName apiName;

    private LocalDate usageDate;

    private int callCount;

    private Integer dailyLimit;          // 그날 한도. 없으면 null (세기만)

    private LocalDateTime stoppedAt;     // 한도에 닿아서 멈춘 시각

    /* 한도에 처음 닿았을 때 한 번만 시각을 남김 (관리자 화면 7.4에서 보여 줌) */
    public void markStopped(LocalDateTime now) {
        if (this.stoppedAt == null) {
            this.stoppedAt = now;
        }
    }
}