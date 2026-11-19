package com.mercury.backend.library.dto;

import java.util.List;

/*
 * [5.2b] 서울 수집 반영 결과
 * linked      : 연결된(CONFIRMED) 도서관에 반영한 줄
 * newCodes    : 처음 보는 일련번호 → 후보로 올린 줄
 * changed     : 이름·주소·좌표·구가 지난번과 달라 CHANGED 표시한 줄
 * updated     : 실제로 칸이 바뀐 도서관 수 (전화·운영시간 등)
 * hoursChanged: library_hours를 새로 쓴 도서관 수
 * deactivated : 숨긴 도서관 수 (R10)
 * reactivated : 다시 보이게 한 도서관 수
 * parseFail   : 운영시간 파싱 실패 수 (R7, 휴관중·관리자 입력 제외)
 */
public record LibrarySyncResult(
        int linked,
        int newCodes,
        int changed,
        int updated,
        int hoursChanged,
        int deactivated,
        int reactivated,
        int parseFail,
        List<LibrarySyncNote> notes) {
}