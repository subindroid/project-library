package com.mercury.backend.member.dto;

import com.mercury.backend.member.domain.AgeGroup;
import com.mercury.backend.member.domain.Gender;

/* [7.5] NOTI-02: 인기 도서 알림을 받을 회원 한 명 (알림 문구를 연령대·성별로 다르게 만들려고) */
public record PushProfile(Long memberId, AgeGroup ageGroup, Gender gender) {
}
