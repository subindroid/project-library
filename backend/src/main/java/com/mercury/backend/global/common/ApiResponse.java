package com.mercury.backend.global.common;

import com.mercury.backend.global.exception.ErrorBody;

public record ApiResponse<T>(boolean success, T data, ErrorBody error) {
    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<T>(true, data, null);
    }

    public static ApiResponse<Void> fail(ErrorBody error) {
        return new ApiResponse<Void>(false, null, error);
    }

}
