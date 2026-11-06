package com.mercury.backend.global.exception;

public record ErrorBody(String code, String message, Object detail) {
    public static ErrorBody of(ErrorCode errorCode, Object detail) {
        return new ErrorBody(errorCode.name(), errorCode.getMessage(), detail);
    }
}
