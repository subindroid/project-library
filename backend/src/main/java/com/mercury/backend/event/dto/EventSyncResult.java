package com.mercury.backend.event.dto;

/*
 * [6.1] 행사 저장이 끝난 뒤 건수 (수집 기록 detail에 씀)
 * matched + unmatched + notNeeded = 이번에 받은 책 행사 수 (관리자가 고친 행사 제외)
 */
public record EventSyncResult(
        int inserted,        // 새로 넣음
        int updated,         // 값이 바뀌어서 고침
        int unchanged,       // 그대로
        int skippedManual,   // 관리자가 고친 행사라 건너뜀 (E8)
        int matched,         // 도서관 연결됨
        int unmatched,       // 장소에 '도서관'이 있는데 못 찾음 → 관리자가 연결
        int notNeeded,       // 도서관 행사 아님 (서점·문화센터 등)
        int deletedOld,      // 끝난 지 90일 지나서 지움
        boolean firstRun) {  // 이번이 첫 수집이었나 (알림 보낸 것으로 쳐 둠)

    public int saved() {
        return inserted + updated + unchanged;
    }
}