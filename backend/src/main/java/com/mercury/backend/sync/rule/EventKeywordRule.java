package com.mercury.backend.sync.rule;

import java.util.List;

/*
 * [6.1] 책 관련 행사 고르기 (규칙 E4·E5, 노션 PGM-04 ①)
 * 제목·장소·기관명(TITLE·PLACE·ORG_NAME)을 이어 붙여서 포함 키워드 20개 중 하나라도 있으면 고름
 * '책' 한 글자는 제외어 12개(산책·정책 …)를 먼저 지운 뒤에도 남아 있을 때만 쳐요
 *   예) "한강 산책 프로그램" → 산책을 지우면 '책'이 없음 → 안 고름
 *       "산책하며 읽는 그림책" → 그림책이 키워드라 고름
 * '북' 한 글자는 키워드가 아니에요(북한·북서울·노트북 걸러내려고)
 * PROGRAM(안내 글)은 검사 안 함 (승은 조사: 넣어도 13건만 늘어남)
 * 띄어쓰기는 지우고 비교해요 ("작가와의 만남" = "작가와의만남")
 */
public final class EventKeywordRule {

    static final List<String> INCLUDE = List.of(
            "도서관", "독서", "북토크", "북콘서트", "북페어", "북마켓", "북스타트", "그림책", "동화", "낭독",
            "필사", "작가와의만남", "저자", "문학", "시인", "소설", "인문학", "서점", "책방");   // + '책' (아래에서 따로)
    static final List<String> BOOK_EXCLUDE = List.of(
            "산책", "정책", "책임", "책상", "대책", "책장", "방책", "책략", "문책", "자책", "책무", "실책");

    private EventKeywordRule() {
    }

    public static boolean isBookEvent(String title, String place, String orgName) {
        String text = squash(title) + "|" + squash(place) + "|" + squash(orgName);
        for (String keyword : INCLUDE) {
            if (text.contains(keyword)) {
                return true;
            }
        }
        String withoutExcluded = text;
        for (String word : BOOK_EXCLUDE) {
            withoutExcluded = withoutExcluded.replace(word, "");
        }
        return withoutExcluded.contains("책");
    }

    private static String squash(String s) {
        return s == null ? "" : s.replaceAll("\\s+", "");
    }
}