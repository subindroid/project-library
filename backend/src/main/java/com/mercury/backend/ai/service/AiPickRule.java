package com.mercury.backend.ai.service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.random.RandomGenerator;

import com.mercury.backend.ai.service.BookMatcher.Verdict;
import com.mercury.backend.book.domain.Book;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;

/*
 * [7.1] AI 추천에서 "화면 5권"을 고르는 규칙 모음 (static → 스프링·DB 없이 테스트, VisitTimeRule과 같음)
 *  ① 성별·연령대 값 → 프롬프트에 넣을 한국어
 *  ② 카카오 통과 책 중 읽은 책·같은 책 빼기 → 고른 장르를 번갈아 5권 (11/2 v3 "장르 번갈아", AI-05)
 *  ③ 모자라면 인기 대출 ALL/ALL에서 랜덤 (AI-05 ⑤, 읽은 책·이미 고른 책 빼고)
 */
public final class AiPickRule {

    public static final int SHOW_COUNT = 5;                                  // 화면 권수
    public static final String POPULAR_REASON = "요즘 서울에서 많이 빌린 책이에요.";  // API 목록 v2 예시 그대로

    private static final Map<String, String> GENDER = Map.of(
            "FEMALE", "여성", "MALE", "남성", "NONE", "선택 안 함");
    private static final Map<String, String> AGE = Map.of(
            "TEENS", "10대", "TWENTIES", "20대", "THIRTIES", "30대", "FORTIES", "40대",
            "FIFTIES_PLUS", "50대 이상", "NONE", "선택 안 함");

    private AiPickRule() {
    }

    /* ① 없거나 모르는 값 → 400 field gender / ageGroup (NONE = "선택 안 함"도 꼭 보내야 함 [제안]) */
    public static String genderLabel(String gender) {
        return label(GENDER, gender, "gender");
    }

    public static String ageLabel(String ageGroup) {
        return label(AGE, ageGroup, "ageGroup");
    }

    private static String label(Map<String, String> table, String value, String field) {
        String label = value == null ? null : table.get(value);
        if (label == null) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", field));
        }
        return label;
    }

    /*
     * ② passed = 카카오 확인 통과 책 (AI 순서). 돌려주는 값 = 화면에 올릴 책 (최대 SHOW_COUNT)
     *   - 읽은 책 빼기: ISBN이 같거나, 제목을 정리한 글자가 같으면 (다른 판도 막으려고)
     *   - 같은 ISBN 두 번 → 처음 것만
     *   - 고른 장르를 번갈아 한 권씩 → 남은 자리는 AI 순서대로 나머지 (장르 밖 책은 마지막에만)
     */
    public static List<Verdict> chooseAi(List<Verdict> passed, List<String> chosenGenres,
            Set<String> readIsbns, Set<String> readTitles) {
        List<Verdict> clean = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (Verdict v : passed) {
            String isbn = v.doc().isbn13();
            boolean read = readIsbns.contains(isbn)
                    || readTitles.contains(BookMatchRule.normTitle(v.doc().title()))
                    || readTitles.contains(BookMatchRule.normTitle(v.pick().title()));
            if (!read && seen.add(isbn)) {
                clean.add(v);
            }
        }

        Map<String, List<Verdict>> byGenre = new LinkedHashMap<>();       // 고른 순서대로 줄 세움
        for (String g : chosenGenres) {
            byGenre.put(g, new ArrayList<>());
        }
        for (Verdict v : clean) {
            List<Verdict> list = byGenre.get(v.pick().genre());
            if (list != null) {
                list.add(v);
            }
        }

        List<Verdict> picked = new ArrayList<>();
        boolean added = true;
        while (picked.size() < SHOW_COUNT && added) {                    // 한 바퀴에 장르마다 한 권
            added = false;
            for (List<Verdict> list : byGenre.values()) {
                if (!list.isEmpty() && picked.size() < SHOW_COUNT) {
                    picked.add(list.removeFirst());
                    added = true;
                }
            }
        }
        for (Verdict v : clean) {                                        // 장르 밖 책은 자리가 남을 때만
            if (picked.size() >= SHOW_COUNT) {
                break;
            }
            if (!picked.contains(v)) {
                picked.add(v);
            }
        }
        return picked;
    }

    /*
     * ③ popular = 인기 대출 ALL/ALL 순위 순서. 섞어서 need권 (제외: ISBN 또는 정리한 제목이 겹치면)
     * random을 밖에서 받는 까닭: 테스트에서 씨앗(seed)을 고정하면 늘 같은 결과
     */
    public static List<Book> fillPopular(List<Book> popular, Collection<String> excludedIsbns,
            Collection<String> excludedTitles, int need, RandomGenerator random) {
        if (need <= 0) {
            return List.of();
        }
        List<Book> pool = new ArrayList<>();
        for (Book b : popular) {
            if (!excludedIsbns.contains(b.getIsbn13())
                    && !excludedTitles.contains(BookMatchRule.normTitle(b.getTitle()))) {
                pool.add(b);
            }
        }
        List<Book> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        while (out.size() < need && !pool.isEmpty()) {
            Book b = pool.remove(random.nextInt(pool.size()));            // 하나 뽑고 빼기 (같은 책 두 번 안 나옴)
            if (seen.add(BookMatchRule.normTitle(b.getTitle()))) {        // 같은 책 다른 판(ISBN만 다름)도 한 번만
                out.add(b);
            }
        }
        return out;
    }
}
