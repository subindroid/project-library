package com.mercury.backend.library.dto;

/*
 * [5.2b] 반영하다가 사람이 봐야 할 일이 생긴 줄 (수집 쪽이 data_sync_issue FIXED로 저장)
 * ruleCode = "R4"(새 코드·변경), "R7"(파싱 실패), "R10"(숨김·다시 나옴)
 */
public record LibrarySyncNote(String ruleCode, String targetKey, String rawValue, String reason) {
}