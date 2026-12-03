package com.mercury.backend.notification.dto;

import jakarta.validation.constraints.Size;

/*
 * [8.3] API-ADM-15 PATCH /api/admin/notices/{id} 요청: 보낸 칸만 바꿈 (안 보낸 칸 = null = 그대로)
 * 예) 숨기기만 { "visible": false } / 제목만 { "title": "새 제목" }
 * 빈 글자("")는 서비스가 400으로 막아요 (@NotBlank를 붙이면 null(안 보냄)도 막혀서 여기선 길이만 봄)
 */
public record NoticeEditRequest(
        @Size(max = 100) String title,
        @Size(max = 5000) String content,
        Boolean visible) {

    /* 아무 칸도 안 보냈나 (실수로 {} 보냄 → 400) */
    public boolean isEmpty() {
        return title == null && content == null && visible == null;
    }
}
