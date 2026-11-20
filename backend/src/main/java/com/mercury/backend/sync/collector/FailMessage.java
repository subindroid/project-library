package com.mercury.backend.sync.collector;

import java.util.regex.Pattern;

/*
 * 수집 실패 이유를 로그·data_sync_log.error_message에 남길 글자로 바꿈 (11/20, 키 노출 사고 뒤)
 *
 * 왜: 예외 메시지에 요청 주소가 통째로 들어오는 경우가 있어요.
 *     예) 주소가 잘못되면 "Illegal character ... http://data4library.kr/api/...?authKey=진짜키"
 *     그대로 남기면 API 키가 로그·DB·관리자 화면에 보여요.
 * 그래서 주소 속 키 자리를 *** 로 가려요.
 *   - 쿼리 키: authKey=… / ServiceKey=… / serviceKey=… / apiKey=… (정보나루, 공공데이터포털)
 *   - 서울 열린데이터: 주소 경로에 키가 들어가요 → openapi.seoul.go.kr:8088/키/ 의 키 자리
 */
public final class FailMessage {

    private static final Pattern QUERY_KEY = Pattern.compile("(?i)((?:authKey|serviceKey|apiKey)=)[^&\\s\"'<>]+");
    private static final Pattern SEOUL_PATH_KEY = Pattern.compile("(openapi\\.seoul\\.go\\.kr:8088/)[^/\\s]+");
    private static final int MAX_LENGTH = 500;   // 너무 긴 스택 메시지는 잘라서 저장

    private FailMessage() {
    }

    /* 예외 → 남겨도 되는 글자. 메시지가 없으면 예외 이름 */
    public static String of(RuntimeException e) {
        String message = e.getMessage();
        if (message == null || message.isBlank()) {
            return e.getClass().getSimpleName();
        }
        return mask(message);
    }

    /* 글자 안의 키 자리를 *** 로 */
    static String mask(String text) {
        String masked = QUERY_KEY.matcher(text).replaceAll("$1***");
        masked = SEOUL_PATH_KEY.matcher(masked).replaceAll("$1***");
        return masked.length() > MAX_LENGTH ? masked.substring(0, MAX_LENGTH) + "…" : masked;
    }
}
