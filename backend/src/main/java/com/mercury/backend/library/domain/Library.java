package com.mercury.backend.library.domain;

import java.math.BigDecimal;

import com.mercury.backend.global.common.BaseTimeEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
 * library: 도서관 (ERD v8 4-5)
 * - id는 최종 목록의 library_id 그대로 (새 도서관은 1340부터 자동 증가)
 * - 이름·주소·좌표는 수집이 덮어쓰지 않아요 (데이터 점검 규칙 1-1)
 * - updated_by(관리자)는 member 엔티티가 생기면 연결. 지금은 번호만
 * - status·active·lendingType은 처음 값을 DB DEFAULT와 같게 해 둠.
 *   JPA는 INSERT할 때 모든 칸 값을 직접 넣어서 DB DEFAULT가 안 먹어요
 *   (안 채우면 status = null → NOT NULL 오류, active = false → 숨김 도서관으로 저장)
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Library extends BaseTimeEntity {

    @Id // 기본 키
    @GeneratedValue(strategy = GenerationType.IDENTITY) // AUTO_INCREMENT
    private Long id;

    @Enumerated(EnumType.STRING)
    private LibrarySource source; // SEOUL / MANUAL

    private String name;

    @Enumerated(EnumType.STRING)
    private LibraryType libraryType;

    @ManyToOne(fetch = FetchType.LAZY) // 도서관 여러 개 -> 구 하나(N:1)
    @JoinColumn(name = "district_code") // FK 칸 이름
    private District district;

    private String address;

    private String phone;

    private String homepageUrl;

    @Column(precision = 10, scale = 7) // DECIMAL(10,7) 전체 10자리 중 소수 7자리
    private BigDecimal lat;        // 위도. 서울 범위 밖이면 null (R3)

    @Column(precision = 10, scale = 7)
    private BigDecimal lng;        // 경도

    @Enumerated(EnumType.STRING)
    private LibraryStatus status = LibraryStatus.OPEN;            // DB DEFAULT 'OPEN'

    private boolean active = true;                                  // DB DEFAULT TRUE. false = 숨김 (지우지 않음)

    @Enumerated(EnumType.STRING)
    private LendingType lendingType = LendingType.LENDABLE;       // DB DEFAULT 'LENDABLE'

    private String notice;

    private String hoursRaw;       // 운영시간 원문 (항상 저장)

    private boolean hoursParseOk;  // 파싱 성공 여부 (false면 운영시간 필터에서 빠짐)

    private boolean hoursManual;   // 관리자가 직접 입력 → 수집이 library_hours를 덮어쓰지 않음

    private String closedRaw;      // 휴관일 원문

    private String closedWeekdays; // "MON", "SAT,SUN"

    private Boolean closedOnHoliday;   // 모르면 null이라 boolean이 아니라 Boolean

    private String closedNthRule;  // "2,4:MON"

    private Long updatedBy;        // 마지막으로 고친 관리자 번호 (수집이 고치면 null)
}
