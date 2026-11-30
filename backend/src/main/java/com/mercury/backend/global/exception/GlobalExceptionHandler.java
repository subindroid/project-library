package com.mercury.backend.global.exception;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import com.mercury.backend.global.common.ApiResponse;

import lombok.extern.slf4j.Slf4j;

/*
 * 서버에서 난 예외를 { success:false, data:null, error:{code, message, detail} } 로 바꿈 (API 목록 0-2)
 * 우리가 만든 BusinessException 외에 스프링이 던지는 흔한 오류도 같은 모양으로 바꿈.
 *  1) BusinessException      : 우리가 던진 오류 → ErrorCode 그대로
 *  2) @Valid 검사 실패        : 400 INVALID_INPUT
 *  3) 잘못된 JSON, 파라미터 누락, 타입 : 400 INVALID_INPUT
 *  4) 없는 주소               : 404 NOT_FOUND
 *  5) 그 밖의 모든 예외        : 500 INTERNAL_ERROR
 * TODO(5.4): 405(메서드 안 맞음), 415(Content-Type 안 맞음)는 지금 5)로 가서 500이 됨 
 */
@Slf4j
@RestControllerAdvice // 전역 예외 처리용 어노테이션
public class GlobalExceptionHandler {
    // 1) 우리가 일부러 던진 오류 -> throw new BusinessException(...) : 아직 쓰는 API가 없어 컴파일만 확인
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiResponse<Void>> handleBusiness(BusinessException e) {
        return toResponse(e.getErrorCode(), e.getDetail());
    }

    // 2) @Valid 검사 실패 -> INVALID_INPUT : 아직 쓰는 API가 없어 컴파일만 확인
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleValid(MethodArgumentNotValidException e) {
        FieldError fieldError = e.getBindingResult().getFieldError();
        Object detail = (fieldError == null) ? null : Map.of("field", fieldError.getField());
        return toResponse(ErrorCode.INVALID_INPUT, detail);
    }

    // 3) 요청 모양이 틀림 -> INVALID_INPUT : 아직 쓰는 API가 없어 컴파일만 확인
    @ExceptionHandler({
            HttpMessageNotReadableException.class,
            MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class
    })
    public ResponseEntity<ApiResponse<Void>> handleBadRequest(Exception e) {
        return toResponse(ErrorCode.INVALID_INPUT, null);
    }

    // 3-1) [6.7 사진] 올린 파일 문제 -> IMAGE_INVALID
    //   MaxUploadSizeExceededException: 5MB(application.properties multipart) 넘음 (MultipartException의 자식이라 같이 잡힘)
    //   MultipartException: multipart/form-data가 아닌 요청 등
    @ExceptionHandler(MultipartException.class)
    public ResponseEntity<ApiResponse<Void>> handleMultipart(MultipartException e) {
        return toResponse(ErrorCode.IMAGE_INVALID, null);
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
