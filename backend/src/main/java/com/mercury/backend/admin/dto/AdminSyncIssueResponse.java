package com.mercury.backend.admin.dto;

import com.mercury.backend.sync.domain.DataSyncIssue;
import com.mercury.backend.sync.domain.IssueType;

/* [8.2] 수집 제외·보정 한 줄 (API-ADM-03). ruleCode = 데이터 점검 규칙 번호(R1, E6, P4 …) */
public record AdminSyncIssueResponse(
        Long id,
        IssueType issueType,   // EXCLUDED(뺌) / FIXED(고쳐서 넣음·사람이 볼 것)
        String ruleCode,
        String targetKey,      // 서울 일련번호, 행사 cultcode 같은 원본 번호
        String rawValue,
        String reason) {

    public static AdminSyncIssueResponse from(DataSyncIssue i) {
        return new AdminSyncIssueResponse(i.getId(), i.getIssueType(), i.getRuleCode(), i.getTargetKey(),
                i.getRawValue(), i.getReason());
    }
}
