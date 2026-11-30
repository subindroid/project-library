package com.mercury.backend.library.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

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

        /*
     * [5.2b] R4: 처음 보는 서울 일련번호 → 후보(SUGGESTED + NEW_CODE)로만 올려요
     * 도서관(library_id)은 비워 둬요: 관리자가 승인할 때 붙이거나 새 도서관을 만들어요(ADM-03)
     * matchMethod = 비슷한 도서관을 어떻게 찾았나(NAME/COORD), 못 찾았으면 MANUAL(사람이 직접)
     */
    public static LibraryCodeLink newSeoulCode(String seqNo, MatchMethod matchMethod, String extName, String extAddress,
            BigDecimal extLat, BigDecimal extLng, String extDetail, LocalDateTime now) {
        LibraryCodeLink link = new LibraryCodeLink();
        link.source = ExternalSource.SEOUL;
        link.sourceCode = seqNo;
        link.status = LinkStatus.SUGGESTED;
        link.reviewReason = ReviewReason.NEW_CODE;
        link.matchMethod = matchMethod;
        link.extName = extName;
        link.extAddress = extAddress;
        link.extLat = extLat;
        link.extLng = extLng;
        link.extDetail = extDetail;
        link.lastSeenAt = now;
        return link;
    }

    /*
     * [5.2b] R4: 이번 수집 값을 ext_*에 적고, 지난번과 달라진 칸 이름을 돌려줘요
     * 지난번 값이 없으면(처음 수집) 비교하지 않아요 → 첫 수집 때 1,316곳이 전부 CHANGED가 되지 않게
     * 바뀐 게 있으면 review_reason = CHANGED (연결은 그대로)
     * detailChanges = ext_detail 안에서 바뀐 칸 이름(구·전화·홈페이지). 서비스가 지난번 JSON과 비교해서 넘겨줘요 (11/20)
     */
    public List<String> recordSeen(String extName, String extAddress, BigDecimal extLat, BigDecimal extLng,
            String extDetail, List<String> detailChanges, LocalDateTime now) {
        List<String> changed = new ArrayList<>();
        if (this.extName != null && !Objects.equals(this.extName, extName)) {
            changed.add("이름");
        }
        if (this.extAddress != null && !Objects.equals(this.extAddress, extAddress)) {
            changed.add("주소");
        }
        if ((this.extLat != null || this.extLng != null) && !(sameNumber(this.extLat, extLat) && sameNumber(this.extLng, extLng))) {
            changed.add("좌표");
        }
        changed.addAll(detailChanges);
        this.extName = extName;
        this.extAddress = extAddress;
        this.extLat = extLat;
        this.extLng = extLng;
        this.extDetail = extDetail;
        this.lastSeenAt = now;
        if (!changed.isEmpty() && this.status == LinkStatus.CONFIRMED) {
            this.reviewReason = ReviewReason.CHANGED;
        }
        return changed;
    }

    /* [5.2b] R10: 이번 수집에 안 나옴 */
    public void markMissing() {
        this.reviewReason = ReviewReason.MISSING;
    }

    /* [5.2b] R10: 다시 나옴 → 사유 지우기 */
    public void clearMissing() {
        if (this.reviewReason == ReviewReason.MISSING) {
            this.reviewReason = null;
        }
    }

    /* 37.5000000과 37.5는 같은 수 (DB에서 읽으면 소수 7자리라 equals로는 다르게 나옴) */
    private static boolean sameNumber(BigDecimal a, BigDecimal b) {
        if (a == null || b == null) {
            return a == b;
        }
        return a.compareTo(b) == 0;
    }

    /*
     * [8.2] 관리자 승인 (API-ADM-11 CONFIRM·CHANGE)
     * library = 붙일 도서관 (CONFIRM이면 원래 후보 또는 새로 만든 도서관, CHANGE면 관리자가 고른 도서관)
     * manual = true면 사람이 직접 고른 것 → match_method = MANUAL
     */
    public void confirm(Library library, boolean manual, Long adminId, LocalDateTime now) {
        this.library = library;
        this.status = LinkStatus.CONFIRMED;
        this.reviewReason = null;
        if (manual) {
            this.matchMethod = MatchMethod.MANUAL;
        }
        this.confirmedAt = now;
        this.updatedBy = adminId;
    }

    /* [8.2] 거절·해제 (REJECT): 연결을 풀고 다시는 수집이 안 봐요(R4). 도서관은 그대로 둠(숨기지 않음) */
    public void reject(Long adminId) {
        this.library = null;
        this.status = LinkStatus.REJECTED;
        this.reviewReason = null;
        this.updatedBy = adminId;
    }

    /* [8.2] 확인만 (ACKNOWLEDGE·APPLY 뒤): 사유만 지움, 연결은 그대로 */
    public void clearReview(Long adminId) {
        this.reviewReason = null;
        this.updatedBy = adminId;
    }
}
