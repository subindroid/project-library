package com.mercury.backend.global.exception;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import com.mercury.backend.global.common.ApiResponse;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {
    // 4) 없는 주소 -> NOT_FOUND
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleNoResource(NoResourceFoundException e) {
        return toResponse(ErrorCode.NOT_FOUND, null);
    }

    private ResponseEntity<ApiResponse<Void>> toResponse(ErrorCode errorCode, Object detail) {
        return ResponseEntity
                .status(errorCode.getStatus())
                .body(ApiResponse.fail(ErrorBody.of(errorCode, detail)));
    }
}
