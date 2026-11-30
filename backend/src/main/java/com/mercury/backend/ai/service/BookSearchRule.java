package com.mercury.backend.ai.service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.mercury.backend.ai.dto.AiBookSearchPick;
import com.mercury.backend.ai.service.BookMatcher.Verdict;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;

/*
 * [7.3] AI 책찾기 규칙 (static → 스프링·DB 없이 테스트)
 *  ① 요청 검사: mode PLOT/QUOTE (아니면 400 {field: mode}), text 비었으면 400 {field: text}, 200자 넘으면 SENTENCE_TOO_LONG
 *  ② 카카오 통과 책 → 잘 맞는 책 최대 3 + 비슷한 책 최대 2 (AI-07 ②). 적으면 있는 만큼만 (억지로 안 채움)
 */
public final class BookSearchRule {

    public static final int MATCH_MAX = 3;
    public static final int SIMILAR_MAX = 2;

    private BookSearchRule() {
    }

    /* 화면에서 고른 것 = PLOT / QUOTE 두 가지뿐 */
    public static BookSearchMode mode(String mode) {
        if (mode != null) {
            for (BookSearchMode m : BookSearchMode.values()) {
                if (m.name().equals(mode)) {
                    return m;
                }
            }
        }
        throw new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", "mode"));
    }

    /* 앞뒤 공백을 뺀 글. 글자 수는 이모지도 1글자 (말로 검색과 같은 200자, NFR-07) */
    public static String checkText(String text) {
        if (text == null || text.isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", "text"));
        }
        String t = text.strip();
        if (t.codePointCount(0, t.length()) > SearchConditionRule.MAX_SENTENCE) {
            throw new BusinessException(ErrorCode.SENTENCE_TOO_LONG);
        }
        return t;
    }

    /* ② 결과: 화면에 올릴 책 (Verdict = 카카오 확인 결과, 7.1 BookMatcher) */
    public record Split(List<Verdict> matches, List<Verdict> similar) {
    }

    /*
     * picks와 verdicts는 같은 순서 (BookMatcher가 AI 순서 그대로 돌려줘요) → i번째끼리 짝
     * 1바퀴: MATCH만 골라 최대 3 → 2바퀴: SIMILAR만 골라 최대 2 (잘 맞는 책이 먼저 자리를 차지하게)
     * 빼는 것: 카카오에서 못 찾은 책, 이미 고른 책과 ISBN이나 정리한 제목이 같은 책(다른 판)
     * 4번째 MATCH를 비슷한 책으로 옮기지 않아요 [제안]: 구절 찾기에서 "그 구절이 나온 책"이 "비슷한 책"에 보이면 이상해서
     */
    public static Split split(List<AiBookSearchPick> picks, List<Verdict> verdicts) {
        Set<String> isbns = new HashSet<>();
        Set<String> titles = new HashSet<>();
        List<Verdict> matches = pick(picks, verdicts, "MATCH", MATCH_MAX, isbns, titles);
        List<Verdict> similar = pick(picks, verdicts, "SIMILAR", SIMILAR_MAX, isbns, titles);
        return new Split(matches, similar);
    }

    private static List<Verdict> pick(List<AiBookSearchPick> picks, List<Verdict> verdicts, String kind, int max,
            Set<String> isbns, Set<String> titles) {
        List<Verdict> out = new ArrayList<>();
        for (int i = 0; i < picks.size() && out.size() < max; i++) {
            Verdict v = verdicts.get(i);
            if (!kind.equals(picks.get(i).kind()) || !v.passed()) {
                continue;
            }
            String isbn = v.doc().isbn13();
            String title = BookMatchRule.normTitle(v.doc().title());
            if (isbns.contains(isbn) || titles.contains(title)) {
                continue;                                               // 이미 고른 책 (같은 책·다른 판)
            }
            isbns.add(isbn);
            titles.add(title);
            out.add(v);
        }
        return out;
    }
}
