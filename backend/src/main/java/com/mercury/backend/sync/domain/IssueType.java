package com.mercury.backend.sync.domain;

/* data_sync_issue.issue_type: 저장 안 함(EXCLUDED) / 고쳐서 저장하거나 사람이 봐야 함(FIXED) */
public enum IssueType {
    EXCLUDED, FIXED
}