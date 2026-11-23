package com.mercury.backend.sync.rule;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/* 책 행사 고르기 (E4·E5, 노션 PGM-04 ①). 제목 | 장소 | 기관명 | 고르나 */
class EventKeywordRuleTest {

    @ParameterizedTest(name = "{0} / {1} / {2} → {3}")
    @CsvSource(delimiter = '|', value = {
            "그림책 읽어주는 토요일           | 강남구립 개포도서관 | 강남구 | true",   // 그림책
            "가을 음악회                    | 정독도서관 마당    | 기타   | true",   // 장소에 도서관
            "작가와의 만남: 김작가           | 문화센터          | 기타   | true",   // 띄어 쓴 키워드
            "책 읽는 밤                     | 동네 카페         | 기타   | true",   // '책' 한 글자
            "한강 산책 프로그램              | 한강공원          | 기타   | false",  // 산책만 → 아님
            "청년 정책 설명회                | 구청 대강당       | 기타   | false",  // 정책만 → 아님
            "산책하며 읽는 그림책             | 공원             | 기타   | true",   // 제외어 + 키워드
            "북한 음식 체험                  | 북서울꿈의숲      | 기타   | false",  // '북'만 → 아님
            "노트북 활용 교실                | 주민센터          | 기타   | false",
            "재즈 콘서트                    | 아트홀            | 서울도서관 | true", // 기관명에 도서관
            "[쿼드, 연극의 질문들] 서안화차     | 대학로극장 쿼드    | 서울문화재단 | false",
    })
    void 키워드로_고른다(String title, String place, String org, boolean expected) {
        assertThat(EventKeywordRule.isBookEvent(title, place, org)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource(value = {"'',''"})
    void 빈_값도_괜찮다(String title, String place) {
        assertThat(EventKeywordRule.isBookEvent(title, place, null)).isFalse();
    }
}
