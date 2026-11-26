package com.mercury.backend.readinglog.dto;

import java.time.OffsetDateTime;

import com.mercury.backend.book.domain.Book;
import com.mercury.backend.member.dto.MeResponse;
import com.mercury.backend.readinglog.domain.ReadingLog;

/*
 * [6.6] API-BOOK-07 홈 '방금 올라온 리뷰' 한 줄
 * 칸: id(reading_log 번호, #71 리뷰에서 더하기로 함 → 화면의 key), isbn13, title, coverUrl,
 *     authorName, authorProfile, rating, review(앞 60자), createdAt
 * 비회원이면 review·authorName·authorProfile = null ([11/24] 수빈 결정, 승은 #71 화면과 맞춤)
 *   → 화면은 review === null 이면 "로그인하면 리뷰를 볼 수 있어요" 카드로 가려요
 */
public record RecentReviewResponse(
        Long id,
        String isbn13,
        String title,
        String coverUrl,
        String authorName,
        MeResponse.Profile authorProfile,
        int rating,
        String review,
        OffsetDateTime createdAt) {

    public static final int REVIEW_PREVIEW_LENGTH = 60;    // [제안] API v2 "앞 60자"

    /* loggedIn = 로그인했나. 쓴 사람 이름·프로필(탈퇴 회원 처리 포함)은 ReviewResponse.from과 같은 규칙 */
    public static RecentReviewResponse of(ReadingLog log, Book book, boolean loggedIn) {
        ReviewResponse full = ReviewResponse.from(log);
        return new RecentReviewResponse(
                log.getId(),
                log.getIsbn13(),
                book == null ? null : book.getTitle(),
                book == null ? null : book.getCoverUrl(),
                loggedIn ? full.authorName() : null,
                loggedIn ? full.authorProfile() : null,
                log.getRating(),
                loggedIn ? preview(log.getReview()) : null,
                full.createdAt());
    }

    /*
     * 60글자가 넘으면 60글자 + "…" (글자 수는 이모지도 1글자로 세는 codePoint 기준)
     * substring(0, 60)으로 자르면 이모지 한가운데가 잘려 깨진 글자가 나올 수 있어요
     */
    static String preview(String review) {
        if (review == null || review.codePointCount(0, review.length()) <= REVIEW_PREVIEW_LENGTH) {
            return review;
        }
        int end = review.offsetByCodePoints(0, REVIEW_PREVIEW_LENGTH);
        return review.substring(0, end) + "…";
    }
}
