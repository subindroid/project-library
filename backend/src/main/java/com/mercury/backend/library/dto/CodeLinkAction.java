package com.mercury.backend.library.dto;

/*
 * [8.2] API-ADM-11 코드 연결 처리 종류 (API 초안 2장 + v2 [10/30])
 * CONFIRM     후보(SUGGESTED) → 연결 확정. 붙일 도서관이 없는 서울 새 코드면 이때 도서관을 새로 만듦
 * CHANGE      다른 도서관에 붙이기 (libraryId 필요). 거절했던 줄을 다시 붙일 때도
 * REJECT      틀린 후보·연결 해제 → REJECTED (수집이 다시 안 봄)
 * ACKNOWLEDGE 바뀜(CHANGED)·사라짐(MISSING) 확인만 하고 사유 지우기 (도서관 값은 그대로)
 * APPLY       바뀜(CHANGED) 승인: 서울 값(이름·주소·좌표·구·전화·홈페이지)을 도서관에 덮어쓰기
 */
public enum CodeLinkAction {
    CONFIRM, CHANGE, REJECT, ACKNOWLEDGE, APPLY
}
