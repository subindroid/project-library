package com.mercury.backend.sync.rule;

import java.util.List;

/*
 * 운영시간 파싱 결과
 * ok    : 성공이면 true → library.hours_parse_ok
 * memo  : "OK" 또는 실패 사유 (관리자 "파싱 실패 목록"에 보여 줄 글)
 * slots : 성공했을 때 library_hours에 넣을 줄들 (실패면 빈 목록)
 */
public record HoursParseResult(boolean ok, String memo, List<HoursSlot> slots) {

    public static HoursParseResult success(List<HoursSlot> slots) {
        return new HoursParseResult(true, "OK", slots); // 성공 시 만듦
    }

    public static HoursParseResult fail(String memo) {
        return new HoursParseResult(false, memo, List.of()); // 실패 시 만듦(칸은 빈 목록)
    }
}
