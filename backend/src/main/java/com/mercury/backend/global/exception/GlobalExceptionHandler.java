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
    // 1) 우리가 일부러 던진 오류 -> throw new BusinessException(...) : 아직 쓰는 API가 없어 컴파일만 확인
    // @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiResponse<Void>> handleBusiness(BusinessException e) {
        return toResponse(e.getErrorCode(), e.getDetail());
    }

    // 4) 없는 주소 -> NOT_FOUND : api/nothing 으로 확인 완료
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleNoResource(NoResourceFoundException e) {
        return toResponse(ErrorCode.NOT_FOUND, null);
    }

    // 5) 나머지(예상치 못한 오류) -> INTERNAL_ERROR : 컴파일만 확인. 실제 확인 뒤에 주석 수정 예정.
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleUnexpected(Exception e) {
        log.error("처리하지 못한 오류", e);
        return toResponse(ErrorCode.INTERNAL_ERROR, null);
    }

    private ResponseEntity<ApiResponse<Void>> toResponse(ErrorCode errorCode, Object detail) {
        return ResponseEntity
                .status(errorCode.getStatus())
                .body(ApiResponse.fail(ErrorBody.of(errorCode, detail)));
    }
}
