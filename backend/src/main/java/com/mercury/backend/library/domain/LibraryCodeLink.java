package com.mercury.backend.library.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;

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
 * library_code_link: 외부 코드 연결표 (ERD v8 4-6). 한 줄 = 외부 코드 하나.
 * 수집은 (source, source_code)로 이 줄을 찾아 우리 도서관(library)을 알아내요 (R4).
 * ext_* = 외부 데이터의 마지막 값. 지난번과 다르면 review_reason = CHANGED
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LibraryCodeLink extends BaseTimeEntity { // 외부 코드 하나 = 한 줄 (서울 일련번호, 정보나루 libCode, "NLK")

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    private ExternalSource source;

    private String sourceCode;      // 서울 일련번호, 정보나루 libCode, 국립중앙 "NLK"

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "library_id")
    private Library library;        // 붙일 도서관이 없으면 null

    @Enumerated(EnumType.STRING)
    private LinkStatus status;

    @Enumerated(EnumType.STRING)
    private ReviewReason reviewReason;

    @Enumerated(EnumType.STRING)
    private MatchMethod matchMethod;

    private String extName;

    private String extAddress;

    @Column(precision = 10, scale = 7)
    private BigDecimal extLat;

    @Column(precision = 10, scale = 7)
    private BigDecimal extLng;

    @Column(columnDefinition = "TEXT")
    private String extDetail;       // 나머지 값 JSON 글자. TEXT 칸이라고 분명히 알려 줌 (validate 안전)

    private LocalDateTime lastSeenAt;

    private LocalDateTime confirmedAt;

    private Long updatedBy;
}
