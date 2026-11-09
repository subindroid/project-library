package com.mercury.backend.global.exception;

/*
 * 실패 응답의 error 칸 (데이터 API 노트 > API v2의 0-6)
 * detail은 필요할 때만 넣고, 없으면 null.
 * 에러 발생시 프론트에게 전달할 에러 정보
 */

public record ErrorBody(String code, String message, Object detail) {
    // 전달 받은 에러 정보 조합 후 객체 반환
    public static ErrorBody of(ErrorCode errorCode, Object detail) {
        // enum의 이름과 저장해둔 에러 메시지 가져온 후 새 객체 생성, 반환
        return new ErrorBody(errorCode.name(), errorCode.getMessage(), detail);
    }
}
