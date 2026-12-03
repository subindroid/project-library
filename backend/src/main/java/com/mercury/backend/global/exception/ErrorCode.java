package com.mercury.backend.global.exception;

import org.springframework.http.HttpStatus;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/*
 * 오류 코드(데이터 API 노트 > API v2의 0-6). message는 화면에 그대로 띄워도 됨. 
 */

@Getter
@RequiredArgsConstructor
public enum ErrorCode {
    // 400 : BAD_REQUEST
    INVALID_INPUT(HttpStatus.BAD_REQUEST, "입력값을 확인해 주세요."),
    SENTENCE_TOO_LONG(HttpStatus.BAD_REQUEST, "200자 이내로 입력해 주세요."), // AI 입력 200자 초과 (NFR-07)
    FORBIDDEN_WORD(HttpStatus.BAD_REQUEST, "사용할 수 없는 단어가 들어가 있어요."), // 닉네임이나 리뷰에 금칙어 (BOOK-05)
    IMAGE_INVALID(HttpStatus.BAD_REQUEST, "jpg, png, webp 파일만, 5MB까지 올릴 수 있어요."),
    IMAGE_REJECTED(HttpStatus.BAD_REQUEST, "사용할 수 없는 사진이에요."), // OpenAI Moderation
    CODE_MISMATCH(HttpStatus.BAD_REQUEST, "인증 코드가 맞지 않아요."),
    CODE_EXPIRED(HttpStatus.BAD_REQUEST, "인증 코드를 다시 받아 주세요."), // 코드 만료 or 틀려서 못 쓰는 경우
    // 11/09 피드백 반영하여 추가
    PASSWORD_MISMATCH(HttpStatus.BAD_REQUEST, "비밀번호가 맞지 않아요."),

    // 401
    LOGIN_REQUIRED(HttpStatus.UNAUTHORIZED, "로그인이 필요해요."), // 회원 기능에 비로그인 사용자
    LOGIN_FAILED(HttpStatus.UNAUTHORIZED, "이메일 또는 비밀번호를 확인해 주세요."),

    // 403
    FORBIDDEN(HttpStatus.FORBIDDEN, "권한이 없어요."), // 관리자 아님
    REAUTH_REQUIRED(HttpStatus.FORBIDDEN, "본인 확인이 필요해요."), // 본인 확인 필요하거나 시간 지남
    EMAIL_NOT_VERIFIED(HttpStatus.FORBIDDEN, "이메일 인증을 먼저 해 주세요."), // 인증을 안 끝낸 이메일로 가입 완료 혹은 새 비밀번호 저장

    // 404
    NOT_FOUND(HttpStatus.NOT_FOUND, "찾을 수 없어요."),
    LIBRARY_NOT_FOUND(HttpStatus.NOT_FOUND, "도서관을 찾을 수 없어요."),
    BOOK_NOT_FOUND(HttpStatus.NOT_FOUND, "책을 찾을 수 없어요."),
    EVENT_NOT_FOUND(HttpStatus.NOT_FOUND, "행사를 찾을 수 없어요."),
    NOTICE_NOT_FOUND(HttpStatus.NOT_FOUND, "공지를 찾을 수 없어요."), // [8.3] COMMON-05·ADM-15 (승은 mocks/notices.js와 같은 글자)

    // 409
    EMAIL_DUPLICATED(HttpStatus.CONFLICT, "이미 가입한 이메일이에요."),
    NICKNAME_DUPLICATED(HttpStatus.CONFLICT, "이미 쓰고 있는 닉네임이에요."),
    READING_LOG_DUPLICATED(HttpStatus.CONFLICT, "이미 내 서재에 있는 책이에요."),
    SYNC_RUNNING(HttpStatus.CONFLICT, "같은 수집이 이미 실행 중이에요."),
    NOTICE_PUSH_ALREADY_SENT(HttpStatus.CONFLICT, "오늘은 이미 공지 알림을 보냈어요."), // [8.3] ADM-16 하루 1회 (공지마다가 아니라 하루에 한 번이라 글자만 바꿈)
    PUSH_QUIET_HOURS(HttpStatus.CONFLICT, "밤 9시~아침 9시에는 알림을 보낼 수 없어요."), // [8.3] ADM-16, S15 약속(12/1 결정 로그)
    DUPLICATED(HttpStatus.CONFLICT, "이미 등록돼 있어요."), // [8.3] 금칙어·장르 이름·키워드 칩이 이미 있음. detail {field}
    SELF_ROLE_CHANGE(HttpStatus.CONFLICT, "자기 자신의 관리자 권한은 바꿀 수 없어요."),
    CODE_LINK_TAKEN(HttpStatus.CONFLICT, "이 도서관에는 같은 출처 코드가 이미 연결돼 있어요."), // [8.2] ADM-11, UQ(library_id, source)

    // 423
    LOGIN_LOCKED(HttpStatus.LOCKED, "5분 뒤에 다시 시도해 주세요."), // 이메일 로그인 5번 연속 틀려서 잠김(NFR-08)

    // 429
    // DAILY_LIMIT_EXCEEDED 사용 안 함(11/11 멘토 피드백 반영)
    // DAILY_LIMIT_EXCEEDED(HttpStatus.TOO_MANY_REQUESTS, "오늘 사용할 수 있는 횟수를 다 썼어요."),

    RESEND_TOO_SOON(HttpStatus.TOO_MANY_REQUESTS, "잠시 뒤에 다시 요청해 주세요."), // 같은 이메일로 60초 안에 코드 다시 요청

    // 500
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "문제가 생겼어요, 잠시 뒤에 다시 시도해 주세요."),

    // 502
    EXTERNAL_API_ERROR(HttpStatus.BAD_GATEWAY, "잠시 뒤에 다시 시도해 주세요."), // 외부 API 실패(대체 동작이 없는 곳만)

    // 503
    PUSH_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "지금은 알림을 보낼 수 없어요."), // [8.3] ADM-16, 서버에 VAPID 키가 없음
    AI_FAILED(HttpStatus.SERVICE_UNAVAILABLE, "추천을 만들지 못했어요. 다시 시도해 주세요."); // AI 추천, 책찾기 실패or시간 초과 -> 실패 화면(S10-3)

    private final HttpStatus status;
    private final String message;
}
