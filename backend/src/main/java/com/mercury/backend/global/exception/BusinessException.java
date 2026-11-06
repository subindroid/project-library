package com.mercury.backend.global.exception;

import lombok.Getter;

/*
 * 서비스 코드에서 정해진 오류를 낼 때 던짐.
 * 예) throw new BusinessException(ErrorCode.LIBRARY_NOT_FOUND);
      throw new BusinessException(ErrorCode.LOGIN_LOCKED, Map.of("lockedUntil", "..."));
 */
@Getter
public class BusinessException extends RuntimeException {
    private final ErrorCode errorCode;
    private final Object detail;

    public BusinessException(ErrorCode errorCode) {
        this(errorCode, null);
    }

    public BusinessException(ErrorCode errorCode, Object detail) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
        this.detail = detail;
    }

}
