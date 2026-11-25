package com.mercury.backend.readinglog.service;

import java.util.Map;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;

/*
 * [6.6] 별점·리뷰 값 검사 규칙 (API-LOG-02·03, BOOK-04)
 * DB 없이 부를 수 있게 static만 모았어요 → 테스트(ReadingLogRulesTest)가 바로 불러요
 */
public final class ReadingLogRules {

    public static final int MIN_RATING = 1;
    public static final int MAX_RATING = 5;
    public static final int MAX_REVIEW_LENGTH = 300;     // reading_log.review VARCHAR(300)
    public static final int DEFAULT_SIZE = 20;           // [6.6] 목록 한 번에 20개 (API 0-3 기본)
    public static final int MAX_SIZE = 100;              // [6.6] 한 번에 최대 100개 (다른 목록 API와 같은 규칙)

    private ReadingLogRules() {
        // new ReadingLogRules() 를 못 하게 (static만 쓰는 클래스)
    }

    /* 별점: 꼭 있어야 하고 1~5. 아니면 400 INVALID_INPUT + { "field": "rating" } */
    public static int checkRating(Integer rating) {
        if (rating == null || rating < MIN_RATING || rating > MAX_RATING) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", "rating"));
        }
        return rating;
    }

    /*
     * 리뷰: 앞뒤 공백을 떼고, 비었으면 null (API v2 "빈 글자는 NULL")
     * 300자가 넘으면 400 INVALID_INPUT + { "field": "review" }
     * 글자 수는 codePointCount로 세요. "😀" 같은 이모지는 자바 length()로는 2인데
     * DB(utf8mb4 VARCHAR)는 1글자로 세서, length()로 세면 300자를 못 채우고 막히는 일이 생겨요
     */
    public static String normalizeReview(String review) {
        if (review == null || review.isBlank()) {
            return null;
        }
        String trimmed = review.strip();
        if (trimmed.codePointCount(0, trimmed.length()) > MAX_REVIEW_LENGTH) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", "review"));
        }
        return trimmed;
    }

    /* [6.6] page: 안 보내면 0, 음수면 400 + { "field": "page" } */
    public static int checkPage(Integer page) {
        int p = page == null ? 0 : page;
        if (p < 0) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", "page"));
        }
        return p;
    }

    /* [6.6] size: 안 보내면 20, 0~100만 (0 = 몇 개인지만, API 0-3). 밖이면 400 + { "field": "size" } */
    public static int checkSize(Integer size) {
        int s = size == null ? DEFAULT_SIZE : size;
        if (s < 0 || s > MAX_SIZE) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", "size"));
        }
        return s;
    }

    /* [6.6] 평균 별점을 소수 첫째 자리로 (4.5833 → 4.6). 기록이 없으면(null) 그대로 null */
    public static Double roundAverage(Double average) {
        return average == null ? null : Math.round(average * 10) / 10.0;
    }
}
