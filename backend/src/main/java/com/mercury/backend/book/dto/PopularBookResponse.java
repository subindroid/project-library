package com.mercury.backend.book.dto;

import java.time.LocalDate;
import java.util.List;

import com.mercury.backend.book.domain.ListType;
import com.mercury.backend.member.domain.AgeGroup;
import com.mercury.backend.member.domain.Gender;

/*
 * [6.5] API-BOOK-01 인기 도서 응답 data
 * { listType, ageGroup, gender, periodStart, baseDate, items, page, size, totalCount }
 * - 급상승(TRENDING)은 연령·성별·기간 시작이 없어서 ageGroup·gender·periodStart = null
 * - 아직 수집한 적이 없으면 baseDate = null, items = [], totalCount = 0
 */
public record PopularBookResponse(
        ListType listType,
        AgeGroup ageGroup,
        Gender gender,
        LocalDate periodStart,      // 인기 대출 "최근 30일"의 첫날
        LocalDate baseDate,         // 화면 "2026.11.03 기준"
        List<Item> items,
        int page,
        int size,
        long totalCount) {

    /* 급상승이면 연령·성별·기간 시작을 null로 (화면이 "최근 30일"을 안 그리게) */
    public PopularBookResponse withoutAgeGenderIfTrending() {
        if (listType != ListType.TRENDING) {
            return this;
        }
        return new PopularBookResponse(listType, null, null, null, baseDate, items, page, size, totalCount);
    }

    /* 한 줄: 순위 + 책 (표지는 카카오에 없던 책이면 null → 화면이 기본 표지) */
    public record Item(int ranking, String isbn13, String title, String author, String coverUrl) {
    }
}