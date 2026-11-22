package com.mercury.backend.event.domain;

/* event.match_status: 도서관 연결 상태 (ERD v9 4-9, 규칙 E6). 셋 다 행사 목록에 보여요 */
public enum MatchStatus {
    MATCHED,      // 도서관에 연결됨
    UNMATCHED,    // 장소에 '도서관'이 있는데 연결 못 함 → 관리자가 연결 (ADM-04 ②)
    NOT_NEEDED    // 장소에 '도서관'이 없음 (서점·북카페 등) → 연결 안 함
}