package com.mercury.backend.member.dto;

import com.mercury.backend.member.domain.AgeGroup;
import com.mercury.backend.member.domain.Gender;
import com.mercury.backend.member.domain.ProfileType;

/*
 * [6.7] API-ME-02 PATCH /api/me 요청. "보낸 칸만" 바꿔요 → 안 보낸 칸은 null
 * 칸마다 Boolean(대문자)인 이유: boolean(소문자)은 안 보내면 false가 돼서 "끄기"와 "안 보냄"을 못 가려요
 * 예) { "pushReviewEnabled": false } → 리뷰 알림만 끄고 나머지는 그대로
 */
public record MeUpdateRequest(
        String nickname,
        Gender gender,
        AgeGroup ageGroup,
        ProfileType profileType,
        String profileColor,
        Boolean pushEventEnabled,
        Boolean pushPopularEnabled,
        Boolean pushReviewEnabled) {

    /*
     * 본인 확인(10분)이 필요한 칸이 하나라도 왔나 (API v2 ME-02, 11/4 확정)
     * 닉네임·성별·연령대·프로필 종류·배경색 = 필요 / 알림 3개만 = 필요 없음
     */
    public boolean touchesProfile() {
        return nickname != null || gender != null || ageGroup != null
                || profileType != null || profileColor != null;
    }
}