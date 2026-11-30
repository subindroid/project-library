package com.mercury.backend.notification.dto;

/*
 * [7.5] 알림 하나의 내용 = 서비스 워커(sw.js)가 받는 JSON 그대로 (승은과 약속한 모양)
 * {
 *   "title": "OO도서관 새 행사",          ← 알림 제목 (굵게)
 *   "body":  "「그림책 읽기」 행사가 올라왔어요.",
 *   "url":   "/events/123",               ← 알림을 누르면 열 화면 (우리 사이트 안 주소, / 로 시작)
 *   "tag":   "event-lib-12"               ← 같은 tag 알림은 새 것이 옛것을 덮음 (알림이 쌓이지 않게)
 * }
 * 제목 100자, 내용 300자를 넘으면 자름 (notification_log 칸 길이와 같게)
 */
public record PushMessage(String title, String body, String url, String tag) {

    public PushMessage {
        title = cut(title, 100);
        body = cut(body, 300);
        if (url == null || !url.startsWith("/") || url.startsWith("//")) {
            url = "/";                     // 다른 사이트 주소는 안 받음 (누르면 엉뚱한 사이트가 열리지 않게)
        }
    }

    private static String cut(String s, int max) {
        if (s == null) {
            return "";
        }
        return s.length() <= max ? s : s.substring(0, max);
    }
}
