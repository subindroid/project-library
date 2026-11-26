package com.mercury.backend.ai.service;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import com.mercury.backend.ai.dto.AiBookPick;
import com.mercury.backend.external.kakao.KakaoBookDoc;

/*
 * [7.1] AI가 고른 책 ↔ 카카오 검색 결과 맞추기 규칙 (AI-05 ④, 11/2 테스트 v3의 kakao_verify 1차와 같음)
 *
 *   ① 세트·체험판·큰글자·전자책 같은 상품은 건너뜀, ISBN 13자리(978/979)가 없으면 건너뜀
 *   ② 제목: 괄호 안·끝의 권수·띄어쓰기·특수문자를 빼고 비교 → 같거나, 한쪽이 다른 쪽으로 시작하면 OK
 *      ("소년이 온다" ↔ "소년이 온다 : 한강 장편소설", "해리 포터와 마법사의 돌 1" ↔ "해리 포터와 마법사의 돌")
 *   ③ 저자: AI가 쓴 이름 조각(2글자 이상) 하나라도 카카오 저자 칸에 들어 있으면 OK
 *   ④ 여럿이 맞으면: 제목이 딱 같은 것 → 특별판·리커버가 아닌 것 → 카카오 순서
 *   애매하면 버려요 (없는 책을 보여 주는 것보다 인기 도서로 채우는 게 나아서)
 *   v3의 2차(저자 검색 + 비슷한 제목 0.9)는 안 써요 [제안]: 0.6~0.9 오답이 섞였고(10/29 분석), 카카오를 한 번 더 불러 느려짐
 *
 * 스프링 부품이 아닌 static 메서드 모음이라 테스트가 쉬워요 (VisitTimeRule과 같음)
 */
public final class BookMatchRule {

    // 판 묶기 규칙(10/28)과 같은 "빼는 상품" 단어
    static final List<String> SKIP_WORDS = List.of("세트", "퍼즐", "체험판", "합본", "미니북", "포켓북", "큰글자",
            "큰 글자", "오디오북", "영문판", "중문판", "일문판", "원서", "전자책", "ebook");
    // 있는 책이지만 일반판이 아닐 수 있는 것 → 같은 제목의 다른 결과가 있으면 그걸 먼저
    static final List<String> SOFT_WORDS = List.of("에디션", "리커버", "기념", "한정판", "특별판", "스페셜", "양장");

    private BookMatchRule() {
    }

    /* 카카오 결과들 중 이 책과 맞는 것 하나 (없으면 빈 값) */
    public static Optional<KakaoBookDoc> pickBest(AiBookPick pick, List<KakaoBookDoc> docs) {
        String title = normTitle(pick.title());
        return docs.stream()
                .filter(d -> d.title() != null && !hasWord(d.title(), SKIP_WORDS))      // ①
                .filter(d -> d.isbn13() != null)                                        // ① 978/979 13자리
                .filter(d -> titleMatches(pick.title(), d.title()))                     // ②
                .filter(d -> authorMatches(pick.author(), d.authors()))                 // ③
                .sorted(Comparator.comparing((KakaoBookDoc d) -> !normTitle(d.title()).equals(title))   // ④ false가 앞
                        .thenComparing(d -> hasWord(d.title(), SOFT_WORDS)))
                .findFirst();                       // sorted는 같은 값끼리 원래 순서(카카오 순서)를 지켜요
    }

    /* ② 제목 비교. 너무 짧으면(1글자) 아무 책이나 맞을 수 있어서 안 맞음으로 */
    static boolean titleMatches(String aiTitle, String kakaoTitle) {
        String t = normTitle(aiTitle);
        String k = normTitle(kakaoTitle);
        if (t.length() < 2 || k.length() < 2) {
            return false;
        }
        return k.equals(t) || k.startsWith(t) || t.startsWith(k);
    }

    /* ③ 저자 비교. "J.K. 롤링" → ["jk", "롤링"] 중 하나라도 카카오 저자 글자에 들어 있나 */
    static boolean authorMatches(String aiAuthor, List<String> kakaoAuthors) {
        if (aiAuthor == null || kakaoAuthors == null || kakaoAuthors.isEmpty()) {
            return false;
        }
        String joined = normName(String.join(" ", kakaoAuthors));
        for (String part : aiAuthor.split("[\\s,·]+")) {
            String name = normName(part);
            if (name.length() >= 2 && joined.contains(name)) {
                return true;
            }
        }
        return false;
    }

    /*
     * 제목 다듬기: 괄호 () [] 안 지우기 → 끝의 권수(" 1", " 2권", " 3부") 지우기 → 글자·숫자만 남기고 소문자
     * "아몬드 (반양장)" → "아몬드", "해리 포터와 마법사의 돌 1" → "해리포터와마법사의돌"
     */
    public static String normTitle(String s) {
        if (s == null) {
            return "";
        }
        String t = s.replaceAll("\\(.*?\\)|\\[.*?\\]", "").strip();
        t = t.replaceAll("(?<=\\S)\\s+\\d{1,2}\\s*(권|부)?$", "");
        return t.replaceAll("[^0-9a-zA-Z가-힣]", "").toLowerCase();
    }

    static String normName(String s) {
        return s == null ? "" : s.replaceAll("[^0-9a-zA-Z가-힣]", "").toLowerCase();
    }

    /* 제목에 이 단어 중 하나가 들어 있나 (띄어쓰기 무시) */
    static boolean hasWord(String title, List<String> words) {
        String t = title.replace(" ", "").toLowerCase();
        return words.stream().anyMatch(w -> t.contains(w.replace(" ", "").toLowerCase()));
    }
}
