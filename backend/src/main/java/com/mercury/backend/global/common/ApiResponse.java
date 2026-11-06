package com.mercury.backend.global.common;

import com.mercury.backend.global.exception.ErrorBody;

/*
모든 API 응답 모양 (API 목록 0-2)
성공: { "success": true,  "data": {...}, "error": null }
실패: { "success": false, "data": null,  "error": { "code", "message", "detail" } }
 */

public record ApiResponse<T>(boolean success, T data, ErrorBody error) {
    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<T>(true, data, null);
    }

    public static ApiResponse<Void> fail(ErrorBody error) {
        return new ApiResponse<Void>(false, null, error);
    }

}
