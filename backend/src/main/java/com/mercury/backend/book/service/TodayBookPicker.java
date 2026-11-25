package com.mercury.backend.book.service;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.random.RandomGenerator;

/*
 * [6.6] 오늘의 책 뽑기 규칙 (DB 없이, 그래서 테스트하기 쉬움)
 *   후보 = 인기 대출 전체 연령·전체 성별 최신 목록 앞 100권
 *   최근 7일 안에 뽑힌 책은 빼고 그중에서 랜덤 1권 (ERD 4-24, 요구사항 BOOK-07 ③)
 *   다 빠져서 남는 게 없으면(목록이 아주 작을 때) 빼지 않고 전체에서 뽑아요 [제안]
 *   후보가 아예 없으면(인기 수집을 한 번도 안 함) 빈 값
 * RandomGenerator를 밖에서 받는 이유: 테스트에서 "늘 0번을 고르는" 가짜를 넣으려고 (시계 Clock과 같은 생각)
 */
public final class TodayBookPicker {

    private TodayBookPicker() {
    }

    public static Optional<String> pick(List<String> candidates, Collection<String> recent, RandomGenerator random) {
        // LinkedHashSet = 순서는 지키고 같은 ISBN은 하나만 (같은 책이 두 순위에 있어도 확률이 두 배가 안 되게)
        List<String> unique = List.copyOf(new LinkedHashSet<>(candidates));
        if (unique.isEmpty()) {
            return Optional.empty();
        }
        List<String> fresh = unique.stream().filter(isbn -> !recent.contains(isbn)).toList();
        List<String> pool = fresh.isEmpty() ? unique : fresh;
        return Optional.of(pool.get(random.nextInt(pool.size())));     // 0 ~ pool.size()-1 중 하나
    }
}
