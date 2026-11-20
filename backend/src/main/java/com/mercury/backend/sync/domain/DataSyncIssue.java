package com.mercury.backend.sync.domain;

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
 * data_sync_issue: 수집 때 뺀 줄·사람이 봐야 할 줄 (ERD 4-20, 데이터 점검 규칙 0-2)
 * sync_log_id는 번호만 들고 있어요(관리자 화면이 기록 번호로 찾음, 엔티티 연결은 필요 없음)
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DataSyncIssue {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long syncLogId;

    @Enumerated(EnumType.STRING)
    private IssueType issueType;

    private String ruleCode;           // "R1" ~ "R10" (DB CHECK: ^[RDEPBHT]([1-9]|1[0-9])$)

    private String targetKey;          // 서울 일련번호 등 (50자)

    @Column(columnDefinition = "TEXT")
    private String rawValue;           // 문제가 된 원문

    private String reason;             // 사람이 읽는 사유 (200자)

    public DataSyncIssue(Long syncLogId, IssueType issueType, String ruleCode, String targetKey, String rawValue, String reason) {
        this.syncLogId = syncLogId;
        this.issueType = issueType;
        this.ruleCode = ruleCode;
        this.targetKey = cut(targetKey, 50);
        this.rawValue = rawValue;
        this.reason = cut(reason, 200);
    }

    private static String cut(String s, int max) {
        return (s == null || s.length() <= max) ? s : s.substring(0, max);
    }
}