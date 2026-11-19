package com.mercury.backend.sync.dto;

import com.mercury.backend.sync.domain.IssueType;

/* data_sync_issue에 남길 한 줄 (아직 저장 전). 수집이 성공했을 때만 한꺼번에 저장해요 */
public record IssueData(IssueType type, String ruleCode, String targetKey, String rawValue, String reason) {
}