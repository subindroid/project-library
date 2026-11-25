package com.mercury.backend.readinglog.dto;

import java.time.OffsetDateTime;

import com.mercury.backend.global.config.TimeConfig;
import com.mercury.backend.member.domain.Member;
import com.mercury.backend.member.domain.ProfileType;
import com.mercury.backend.member.dto.MeResponse;
import com.mercury.backend.readinglog.domain.ReadingLog;

/*
 * [6.5] 리뷰 한 줄 (BOOK-03 latestReviews. 6.6의 BOOK-04·BOOK-07도 이 모양)
 * authorProfile은 /api/me의 profile과 같은 모양 { type, color, imageUrl } ([11/23] 결정)
 * 탈퇴한 회원은 이름 "탈퇴한 회원" + 기본 호롱이(색·사진 없음)
 */
public record ReviewResponse(
        Long id,
        String authorName,
        MeResponse.Profile authorProfile,
        int rating,
        String review,
        OffsetDateTime createdAt) {

    static final String WITHDRAWN_NAME = "탈퇴한 회원";

    public static ReviewResponse from(ReadingLog log) {
        Member m = log.getMember();
        boolean withdrawn = m.isWithdrawn();
        String name = withdrawn ? WITHDRAWN_NAME : m.getNickname();
        MeResponse.Profile profile = withdrawn
                ? new MeResponse.Profile(ProfileType.HORONGI, null, null)
                : new MeResponse.Profile(m.getProfileType(), m.getProfileColor(), m.getProfileImageUrl());
        return new ReviewResponse(log.getId(), name, profile, log.getRating(), log.getReview(),
                log.getCreatedAt().atZone(TimeConfig.SEOUL).toOffsetDateTime());
    }
}
