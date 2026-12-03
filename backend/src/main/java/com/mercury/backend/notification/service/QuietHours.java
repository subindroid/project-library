package com.mercury.backend.notification.service;

import java.time.LocalTime;

/*
 * [8.3] 알림을 보내지 않는 시간: 밤 9시 ~ 아침 9시 (S15 문구 "밤 9시~아침 9시에는 알림을 보내지 않아요.", 12/1 결정 로그)
 * 자동 알림(NOTI-01 09:00, NOTI-02 09:10)은 원래 이 시간 밖에서만 돌아서, 지금 이 규칙을 쓰는 곳은 공지 푸시(ADM-16)뿐이에요
 * DB 없이 시각만 보는 규칙이라 static (ManualHoursRule, SearchConditionRule과 같은 방식 → 테스트가 쉬움)
 */
public final class QuietHours {

    static final LocalTime START = LocalTime.of(21, 0);   // 21:00부터 (21:00 정각 포함)
    static final LocalTime END = LocalTime.of(9, 0);      // 09:00 전까지 (09:00 정각은 보내도 됨)

    private QuietHours() {
    }

    /*
     * 밤 시간인가. 자정을 넘는 구간이라 "21:00 이후 또는 09:00 이전" 두 조건을 or로 봐요
     *   20:59 → false / 21:00 → true / 03:00 → true / 08:59 → true / 09:00 → false
     */
    public static boolean isQuiet(LocalTime time) {
        return !time.isBefore(START) || time.isBefore(END);
    }
}
