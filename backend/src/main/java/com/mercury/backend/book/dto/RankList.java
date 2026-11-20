package com.mercury.backend.book.dto;

import java.time.LocalDate;
import java.util.List;

import com.mercury.backend.book.domain.ListType;
import com.mercury.backend.member.domain.AgeGroup;
import com.mercury.backend.member.domain.Gender;

/* 순위 한 묶음 (예: 인기대출 · 2026-11-17 · 20대 · 여). 이 묶음은 통째로 덮어써요 (규칙 P9) */
public record RankList(ListType listType, LocalDate baseDate, LocalDate periodStart, AgeGroup ageGroup,
        Gender gender, List<Rank> ranks) {

    /* 한 줄: seq = 응답 순서, ranking = 순위, loanCount = 대출 수(급상승은 null) */
    public record Rank(int seq, int ranking, String isbn13, Integer loanCount) {
    }
}