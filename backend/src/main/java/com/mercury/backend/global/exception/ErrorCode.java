package com.mercury.backend.global.exception;

import org.springframework.http.HttpStatus;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ErrorCode {
    // 400
    INVALID_INPUT(HttpStatus.BAD_REQUEST, "입력값을 확인해 주세요."),
    SENTENCE_TOO_LONG(HttpStatus.BAD_REQUEST, "200자 이내로 입력해 주세요."),
    FORBIDDEN_WORD(HttpStatus.BAD_REQUEST, "사용할 수 없는 단어가 들어가 있어요."),
    IMAGE_INVALID(HttpStatus.BAD_REQUEST, "jpg, png, webp 파일만, 5MB까지 올릴 수 있어요."),
    IMAGE_REJECTED(HttpStatus.BAD_REQUEST, "사용할 수 없는 사진이에요."),
    CODE_MISMATCH(HttpStatus.BAD_REQUEST, "인증 코드가 맞지 않아요."),
    CODE_EXPIRED(HttpStatus.BAD_REQUEST, "인증 코드를 다시 받아 주세요."),

    // 401
    LOGIN_REQUIRED(HttpStatus.UNAUTHORIZED, "로그인이 필요해요."),
    LOGIN_FAILED(HttpStatus.UNAUTHORIZED, "이메일 또는 비밀번호를 확인해 주세요."),

    // 403
    FORBIDDEN(HttpStatus.FORBIDDEN, "권한이 없어요."),
    REAUTH_REQUIRED(HttpStatus.FORBIDDEN, "본인 확인이 필요해요."),
    EMAIL_NOT_VERIFIED(HttpStatus.FORBIDDEN, "이메일 인증을 먼저 해 주세요."),

    // 404
    NOT_FOUND(HttpStatus.NOT_FOUND, "찾을 수 없어요."),
    LIBRARY_NOT_FOUND(HttpStatus.NOT_FOUND, "도서관을 찾을 수 없어요."),
    BOOK_NOT_FOUND(HttpStatus.NOT_FOUND, "책을 찾을 수 없어요."),
    EVENT_NOT_FOUND(HttpStatus.NOT_FOUND, "행사를 찾을 수 없어요."),

    // 409
    EMAIL_DUPLICATED(HttpStatus.CONFLICT, "이미 가입한 이메일이에요."),
    NICKNAME_DUPLICATED(HttpStatus.CONFLICT, "이미 쓰고 있는 닉네임이에요."),
    READING_LOG_DUPLICATED(HttpStatus.CONFLICT, "이미 내 서재에 있는 책이에요."),
    SYNC_RUNNING(HttpStatus.CONFLICT, "같은 수집이 이미 실행 중이에요."),
    NOTICE_PUSH_ALREADY_SENT(HttpStatus.CONFLICT, "이미 알림을 보낸 공지에요."),
    SELF_ROLE_CHANGE(HttpStatus.CONFLICT, "자기 자신의 관리자 권한은 바꿀 수 없어요."),

    // 423
    LOGIN_LOCKED(HttpStatus.LOCKED, "5분 뒤에 다시 시도해 주세요."),

    // 429
    DAILY_LIMIT_EXCEEDED(HttpStatus.TOO_MANY_REQUESTS, "오늘 사용할 수 있는 횟수를 다 썼어요."),
    RESEND_TOO_SOON(HttpStatus.TOO_MANY_REQUESTS, "잠시 뒤에 다시 요청해 주세요."),

    // 500
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "예상치 못한 오류."),

    // 502
    EXTERNAL_API_ERROR(HttpStatus.BAD_GATEWAY, "잠시 뒤에 다시 시도해 주세요."),

    // 503
    AI_FAILED(HttpStatus.SERVICE_UNAVAILABLE, "추천을 만들지 못했어요. 다시 시도해 주세요.");

    private final HttpStatus status;
    private final String message;
}
