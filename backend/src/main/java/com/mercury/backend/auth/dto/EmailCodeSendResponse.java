package com.mercury.backend.auth.dto;

import java.time.OffsetDateTime;

/* API-AUTH-10 응답: 코드 끝나는 시각, 다시 보내기 되는 시각 (+09:00) */
public record EmailCodeSendResponse(
        OffsetDateTime expiresAt,
        OffsetDateTime resendAvailableAt) {
}