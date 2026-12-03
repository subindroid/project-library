package com.mercury.backend.notification.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/*
 * [8.3] API-ADM-15 POST /api/admin/notices 요청
 * 예) { "title": "서버 점검 안내", "content": "12월 6일 새벽 2시~4시 점검해요.\n그동안은 추천을 못 받아요.", "visible": true }
 * visible을 안 보내면 true(바로 보임). 본문 5,000자는 [제안] (DB는 TEXT라 더 들어가지만 공지로는 충분)
 */
public record NoticeCreateRequest(
        @NotBlank @Size(max = 100) String title,     // 빈 글자·공백만 → 400 {field:"title"}
        @NotBlank @Size(max = 5000) String content,
        Boolean visible) {                           // Boolean(대문자) = 안 보내면 null
}
