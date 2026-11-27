package com.mercury.backend.ai.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.mercury.backend.ai.dto.AiSearchAnswer;
import com.mercury.backend.ai.dto.AiSearchResponse.AiConditions;
import com.mercury.backend.ai.dto.AiSearchResponse.KeywordConditions;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.library.dto.DistrictResponse;

/*
 * [7.2] 말로 검색 규칙 (static이라 스프링·DB 없이)
 * 구는 4개만 가짜로: 0011 마포구, 0017 종로구, 0008 강남구, 0024 중구
 */
class SearchConditionRuleTest {

    private static final List<DistrictResponse> DISTRICTS = List.of(
            new DistrictResponse("0011", "마포구", List.of()),
            new DistrictResponse("0017", "종로구", List.of()),
            new DistrictResponse("0008", "강남구", List.of()),
            new DistrictResponse("0024", "중구", List.of()));
    private static final Map<String, String> CODE_BY_NAME = Map.of("마포구", "0011", "종로구", "0017", "강남구", "0008",
            "중구", "0024");
    private static final Map<String, String> NAME_BY_CODE = Map.of("0011", "마포구", "0017", "종로구", "0008", "강남구",
            "0024", "중구");

    // ---- ① 문장 검사 ----

    @Test
    void 빈_문장은_400_field_sentence() {
        assertThatThrownBy(() -> SearchConditionRule.checkSentence("   "))
                .isInstanceOfSatisfying(BusinessException.class, e -> {
                    assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_INPUT);
                    assertThat(e.getDetail()).isEqualTo(Map.of("field", "sentence"));
                });
    }

    @Test
    void 이백자는_되고_이백일자는_SENTENCE_TOO_LONG_이모지도_1글자() {
        assertThat(SearchConditionRule.checkSentence(" " + "가".repeat(200) + " ")).hasSize(200);   // 앞뒤 공백은 뺌
        assertThat(SearchConditionRule.checkSentence("😀".repeat(200))).isNotNull();             // 자바 length는 400
        assertThatThrownBy(() -> SearchConditionRule.checkSentence("가".repeat(201)))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.SENTENCE_TOO_LONG));
    }

    // ---- ② AI 답 → 조건 ----

    @Test
    void 평일_저녁_마포_예시_그대로() {
        AiConditions c = SearchConditionRule.toConditions(
                answer(List.of("FRI", "MON", "TUE", "WED", "THU", "MON"), "19:00", "21:00", List.of(), "마포구", ""),
                CODE_BY_NAME);
        assertThat(c.days()).containsExactly("MON", "TUE", "WED", "THU", "FRI");   // 같은 값 하나로 + 요일 순서
        assertThat(c.district()).isEqualTo("0011");                                // 이름 → 코드
        assertThat(c.keyword()).isNull();                                          // "" → null
        assertThat(SearchConditionRule.summary(c, NAME_BY_CODE)).isEqualTo("평일 · 19:00~21:00 · 마포구");
    }

    @Test
    void 주말_지금_밤_이름() {
        AiConditions c = SearchConditionRule.toConditions(
                answer(List.of("SAT", "SUN"), "", "", List.of("NIGHT", "OPEN_NOW"), "", "정독도서관"), CODE_BY_NAME);
        assertThat(c.quick()).containsExactly("OPEN_NOW", "NIGHT");
        assertThat(SearchConditionRule.summary(c, NAME_BY_CODE))
                .isEqualTo("주말 · 지금 운영 중 · 밤 9시 넘어서까지 · '정독도서관'");
    }

    @Test
    void 허용값_밖이면_IllegalArgumentException() {
        assertThatThrownBy(() -> SearchConditionRule.toConditions(answer(List.of("HOLIDAY"), "", "", List.of(), "", ""),
                CODE_BY_NAME)).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("days");
        assertThatThrownBy(() -> SearchConditionRule.toConditions(answer(List.of(), "", "", List.of("WEEKEND"), "", ""),
                CODE_BY_NAME)).hasMessageContaining("quick");
        assertThatThrownBy(() -> SearchConditionRule.toConditions(answer(List.of(), "", "", List.of(), "분당구", ""),
                CODE_BY_NAME)).hasMessageContaining("모르는 구");
    }

    @Test
    void LIB01이_400을_낼_시각은_안_내보냄() {
        assertThatThrownBy(() -> SearchConditionRule.toConditions(answer(List.of(), "21:00", "19:00", List.of(), "", ""),
                CODE_BY_NAME)).hasMessageContaining("LIB-01");                          // from > to
        assertThatThrownBy(() -> SearchConditionRule.toConditions(answer(List.of(), "7시", "9시", List.of(), "", ""),
                CODE_BY_NAME)).hasMessageContaining("LIB-01");                          // 모양이 틀림
        assertThatThrownBy(() -> SearchConditionRule.toConditions(answer(List.of(), "19:00", "", List.of(), "", ""),
                CODE_BY_NAME)).hasMessageContaining("LIB-01");                          // 한쪽만
    }

    @Test
    void 조건이_하나도_없거나_도서관뿐이면_실패() {
        assertThatThrownBy(() -> SearchConditionRule.toConditions(answer(List.of(), "", "", List.of(), "", ""),
                CODE_BY_NAME)).hasMessageContaining("조건이 하나도 없음");
        assertThatThrownBy(() -> SearchConditionRule.toConditions(answer(List.of(), "", "", List.of(), "", "도서관"),
                CODE_BY_NAME)).hasMessageContaining("조건이 하나도 없음");
    }

    @Test
    void 요일_이름() {
        assertThat(SearchConditionRule.daysLabel(List.of("WED"))).isEqualTo("수요일");
        assertThat(SearchConditionRule.daysLabel(List.of("MON", "WED"))).isEqualTo("월·수요일");
        assertThat(SearchConditionRule.daysLabel(SearchConditionRule.DAY_CODES)).isEqualTo("매일");
    }

    // ---- ④ AI 실패 → 문장에서 직접 ----

    @Test
    void 키워드_검색_구와_도서관_이름() {
        KeywordConditions a = SearchConditionRule.fallback("퇴근하고 평일 저녁에 갈 수 있는 마포 도서관", DISTRICTS);
        assertThat(a).isEqualTo(new KeywordConditions("0011", null));                // "마포" → 마포구, "도서관"만은 이름 아님
        assertThat(SearchConditionRule.fallbackSummary(a, NAME_BY_CODE)).isEqualTo("마포구 도서관");

        KeywordConditions b = SearchConditionRule.fallback("정독도서관에서 공부하고 싶어", DISTRICTS);
        assertThat(b).isEqualTo(new KeywordConditions(null, "정독도서관"));            // 조사 "에서"는 뗌
        assertThat(SearchConditionRule.fallbackSummary(b, NAME_BY_CODE)).isEqualTo("'정독도서관' 검색");

        KeywordConditions c = SearchConditionRule.fallback("강남구 \"작은도서관\" 찾아줘, 종로도 좋아", DISTRICTS);
        assertThat(c).isEqualTo(new KeywordConditions("0008", "작은도서관"));           // 먼저 나온 구, 따옴표는 뗌
        assertThat(SearchConditionRule.fallbackSummary(c, NAME_BY_CODE)).isEqualTo("강남구 · '작은도서관' 검색");
    }

    @Test
    void 중구는_중구로만_찾고_아무것도_없으면_문장_앞_50자() {
        assertThat(SearchConditionRule.fallback("집중해서 공부할 곳", DISTRICTS).district()).isNull();   // "중" 아님
        assertThat(SearchConditionRule.fallback("중구 도서관", DISTRICTS).district()).isEqualTo("0024");

        KeywordConditions none = SearchConditionRule.fallback("맛집 추천해줘", DISTRICTS);
        assertThat(none).isEqualTo(new KeywordConditions(null, "맛집 추천해줘"));
        assertThat(SearchConditionRule.fallback("가".repeat(80), DISTRICTS).keyword()).hasSize(50);   // LIB-01 50자
    }

    private static AiSearchAnswer answer(List<String> days, String from, String to, List<String> quick,
            String district, String keyword) {
        return new AiSearchAnswer(days, from, to, quick, district, keyword);
    }
}
