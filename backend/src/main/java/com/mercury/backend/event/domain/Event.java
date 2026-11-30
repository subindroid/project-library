package com.mercury.backend.event.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import com.mercury.backend.library.domain.Library;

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
 * event: 도서관·책 관련 행사 (ERD v9 4-9)
 * source_key = 문화포털 cultcode (같은 행사를 또 저장하지 않게, E7)
 * 수집이 절대 안 바꾸는 칸 (E8): hidden, target_group, manual_override, notified_at, updated_by
 * manual_override = TRUE인 행사는 수집이 통째로 건너뜀 (관리자가 고친 값 지키기)
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Event {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String sourceKey;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "library_id")
    private Library library; // 연결 안 됐으면 null

    @Enumerated(EnumType.STRING)
    private MatchStatus matchStatus;

    private String title;
    private String placeRaw;
    private BigDecimal lat;
    private BigDecimal lng;
    private LocalDate startDate;
    private LocalDate endDate;
    private String timeRaw;
    private String target;

    @Enumerated(EnumType.STRING)
    private TargetGroup targetGroup; // 관리자가 고친 대상 (null = 규칙으로 계산)

    private Boolean free; // null = 확인 필요
    private String feeRaw;
    private String category;

    @Column(columnDefinition = "TEXT")
    private String programText;

    private String linkUrl;
    private String imageUrl;
    private boolean hidden;
    private boolean manualOverride;
    private LocalDateTime notifiedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long updatedBy;

    /* [6.3] 행사·프로그램 구분 (기간으로 계산) */
    public EventKind kind() {
        return EventKind.of(startDate, endDate);
    }

    /*
     * [6.3] 화면에 쓸 대상: 관리자가 고친 값(target_group)이 있으면 그 값, 없으면 대상 나누기 규칙(ERD 4-9)
     * 규칙에도 안 맞으면 BOTH (TargetGroupRule 주석 "화면은 '둘 다'로 보고" [제안])
     */
    public TargetGroup effectiveTargetGroup() {
        if (targetGroup != null) {
            return targetGroup;
        }
        return TargetGroupRule.classify(target).orElse(TargetGroup.BOTH);
    }

    /* 수집이 처음 넣는 행사. firstRun이면 알림 보낸 것으로 쳐 둠 (ERD 4-9 "첫 수집 주의") */
    public static Event create(String sourceKey, EventValues v, Library library, MatchStatus status,
            boolean firstRun, LocalDateTime now) {
        Event e = new Event();
        e.sourceKey = sourceKey;
        e.apply(v, library, status);
        e.notifiedAt = firstRun ? now : null;
        e.createdAt = now;
        e.updatedAt = now;
        return e;
    }

    /* 다음 날 수집: 값이 바뀌었으면 고치고 true. manual_override 행은 부르는 쪽에서 미리 건너뜀 */
    public boolean updateBySync(EventValues v, Library library, MatchStatus status, LocalDateTime now) {
        EventValues before = values();
        Long beforeLibrary = this.library == null ? null : this.library.getId();
        MatchStatus beforeStatus = this.matchStatus;
        Long afterLibrary = library == null ? null : library.getId();
        if (before.equals(v) && java.util.Objects.equals(beforeLibrary, afterLibrary) && beforeStatus == status) {
            return false;
        }
        apply(v, library, status);
        this.updatedAt = now;
        return true;
    }

    private void apply(EventValues v, Library library, MatchStatus status) {
        this.library = library;
        this.matchStatus = status;
        this.title = v.title();
        this.placeRaw = v.placeRaw();
        this.lat = v.lat();
        this.lng = v.lng();
        this.startDate = v.startDate();
        this.endDate = v.endDate();
        this.timeRaw = v.timeRaw();
        this.target = v.target();
        this.free = v.free();
        this.feeRaw = v.feeRaw();
        this.category = v.category();
        this.programText = v.programText();
        this.linkUrl = v.linkUrl();
        this.imageUrl = v.imageUrl();
    }

    private EventValues values() {
        return new EventValues(title, placeRaw, lat, lng, startDate, endDate, timeRaw, target, free, feeRaw,
                category, programText, linkUrl, imageUrl);
    }

    /*
     * [8.2] 관리자 보정 (API-ADM-13). 서비스가 "보낸 칸"만 골라서 불러요
     * 도서관·제목·시간·요금 = 수집이 덮어쓰는 칸 → 고치면 manual_override = TRUE (수집이 이 행사를 건너뜀, E8)
     * 대상·숨김 = 원래 수집이 안 건드리는 칸 → manual_override는 안 켬 [제안]
     */
    public void correctLibrary(Library library) {
        this.library = library;
        this.matchStatus = library == null ? MatchStatus.UNMATCHED : MatchStatus.MATCHED;   // 연결 풀면 '미매칭'으로
        this.manualOverride = true;
    }

    public void correctTitle(String title) {
        this.title = title;
        this.manualOverride = true;
    }

    public void correctTimeRaw(String timeRaw) {
        this.timeRaw = timeRaw;
        this.manualOverride = true;
    }

    public void correctFree(Boolean free) {
        this.free = free;                       // null = 다시 '확인 필요'
        this.manualOverride = true;
    }

    public void changeTargetGroup(TargetGroup targetGroup) {
        this.targetGroup = targetGroup;         // null = 규칙으로 계산 (effectiveTargetGroup)
    }

    public void changeHidden(boolean hidden) {
        this.hidden = hidden;
    }

    /* 누가 언제 고쳤나 (event 표는 BaseTimeEntity가 아니라 손으로 적어요) */
    public void touchByAdmin(Long adminId, LocalDateTime now) {
        this.updatedBy = adminId;
        this.updatedAt = now;
    }
}
