package com.mercury.backend.library.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.library.domain.LibraryHours;
import com.mercury.backend.library.dto.LibrarySearchCondition;
import com.mercury.backend.library.dto.LibrarySearchCondition.Quick;
import com.mercury.backend.library.dto.LibrarySearchCondition.Sort;

/*
 * 도서관 찾기 조건 테스트 (스프링 없이 도는 단위 테스트)
 * 오늘 = 4(목)로 가정
 */
class LibrarySearchFilterTest {

    private static final int THURSDAY = 4;

    // 월~목 09:00~18:00, 금 09:00~22:00, 토 10:00~17:00, 일 휴관
    private final List<LibraryHours> hours = List.of(
            hours(1, 9, 0, 18, 0), hours(2, 9, 0, 18, 0), hours(3, 9, 0, 18, 0),
            hours(4, 9, 0, 18, 0), hours(5, 9, 0, 22, 0), hours(6, 10, 0, 17, 0));

    private static LibraryHours hours(int weekday, int oh, int om, int ch, int cm) {
        return new LibraryHours(null, weekday, 1, LocalTime.of(oh, om), LocalTime.of(ch, cm));
    }

    /* 요일·시간·빠른 필터만 넣은 조건 */
    private static LibrarySearchFilter filter(List<String> days, String from, String to, List<Quick> quick) {
        return LibrarySearchFilter.from(new LibrarySearchCondition(
                null, null, days, from, to, quick, null, null, null, null, null, null, null));
    }

    // ---------- 요청 값 검사 ----------

    @Test
    void from만_있고_to가_없으면_400() {
        assertThatThrownBy(() -> filter(null, "18:00", null, null)).isInstanceOf(BusinessException.class);
    }

    @Test
    void from이_to보다_늦으면_400() {
        assertThatThrownBy(() -> filter(null, "20:00", "18:00", null)).isInstanceOf(BusinessException.class);
    }

    @Test
    void 시간_형식이_틀리면_400() {
        assertThatThrownBy(() -> filter(null, "9시", "18:00", null)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> filter(null, "25:00", "26:00", null)).isInstanceOf(BusinessException.class);
    }

    @Test
    void 없는_요일이면_400() {
        assertThatThrownBy(() -> filter(List.of("SAT", "XYZ"), null, null, null)).isInstanceOf(BusinessException.class);
    }

    @Test
    void 위치_없이_거리순이나_반경이면_400() {
        assertThatThrownBy(() -> LibrarySearchFilter.from(new LibrarySearchCondition(
                null, null, null, null, null, null, null, null, null, null, Sort.DISTANCE, null, null)))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> LibrarySearchFilter.from(new LibrarySearchCondition(
                null, null, null, null, null, null, null, null, null, 2.0, null, null, null)))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void 서울_밖_좌표면_400() {
        assertThatThrownBy(() -> LibrarySearchFilter.from(new LibrarySearchCondition(
                null, null, null, null, null, null, null, 35.1, 129.0, null, null, null, null)))   // 부산
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void 기본_정렬은_위치가_있으면_거리순_없으면_이름순() {
        assertThat(filter(null, null, null, null).sort()).isEqualTo(Sort.NAME);
        assertThat(LibrarySearchFilter.from(new LibrarySearchCondition(
                null, null, null, null, null, null, null, 37.5665, 126.978, null, null, null, null)).sort())
                .isEqualTo(Sort.DISTANCE);
    }

    // ---------- 운영시간 조건 ----------

    @Test
    void 그_시간_내내_열려_있어야_맞음() {
        assertThat(filter(List.of("FRI"), "18:00", "21:00", null).matchesHours(hours, null, null, THURSDAY, false)).isTrue();
        assertThat(filter(List.of("MON"), "17:00", "19:00", null).matchesHours(hours, null, null, THURSDAY, false)).isFalse(); // 18시에 닫음
        assertThat(filter(List.of("SAT"), "10:00", "17:00", null).matchesHours(hours, null, null, THURSDAY, false)).isTrue();  // 딱 맞아도 됨
    }

    @Test
    void 요일은_하나라도_맞으면_됨() {
        assertThat(filter(List.of("SAT", "SUN"), null, null, null).matchesHours(hours, null, null, THURSDAY, false)).isTrue();
        assertThat(filter(List.of("SUN"), null, null, null).matchesHours(hours, null, null, THURSDAY, false)).isFalse();
    }

    @Test
    void 밤_필터는_평일_21시_넘어_닫는_곳() {
        assertThat(filter(null, null, null, List.of(Quick.NIGHT)).matchesHours(hours, null, null, THURSDAY, false)).isTrue(); // 금 22:00
        List<LibraryHours> early = List.of(hours(1, 9, 0, 21, 0), hours(6, 9, 0, 23, 0));                                  // 평일 딱 21:00, 토만 23:00
        assertThat(filter(null, null, null, List.of(Quick.NIGHT)).matchesHours(early, null, null, THURSDAY, false)).isFalse();
    }

    @Test
    void 주말_필터는_토일_중_하루라도_여는_곳() {
        assertThat(filter(null, null, null, List.of(Quick.WEEKEND)).matchesHours(hours, null, null, THURSDAY, false)).isTrue();
        List<LibraryHours> weekdayOnly = List.of(hours(1, 9, 0, 18, 0));
        assertThat(filter(null, null, null, List.of(Quick.WEEKEND)).matchesHours(weekdayOnly, null, null, THURSDAY, false)).isFalse();
    }

    @Test
    void 지금_운영_중은_계산기_결과가_true일_때만() {
        LibrarySearchFilter openNow = filter(null, null, null, List.of(Quick.OPEN_NOW));
        assertThat(openNow.matchesHours(hours, null, true, THURSDAY, false)).isTrue();
        assertThat(openNow.matchesHours(hours, null, false, THURSDAY, false)).isFalse();
        assertThat(openNow.matchesHours(hours, null, null, THURSDAY, false)).isFalse();   // 모름은 빠짐
    }

    @Test
    void 오늘이_공휴일이면_공휴일_휴관_도서관은_오늘_요일로_안_셈() {
        LibrarySearchFilter thursday = filter(List.of("THU"), "10:00", "12:00", null);
        assertThat(thursday.matchesHours(hours, true, null, THURSDAY, true)).isFalse();   // 공휴일 휴관
        assertThat(thursday.matchesHours(hours, false, null, THURSDAY, true)).isTrue();   // 공휴일에도 엶
        LibrarySearchFilter friday = filter(List.of("FRI"), "10:00", "12:00", null);
        assertThat(friday.matchesHours(hours, true, null, THURSDAY, true)).isTrue();      // 내일(금)은 상관없음
    }

        // ---------- 검색어 (이름·주소) ----------

    /* 검색어만 넣은 조건 */
    private static LibrarySearchFilter keyword(String word) {
        return LibrarySearchFilter.from(new LibrarySearchCondition(
                word, null, null, null, null, null, null, null, null, null, null, null, null));
    }

    @Test
    void 검색어는_이름이나_주소로_찾음() {
        String name = "역삼푸른솔도서관";
        String address = "서울특별시 강남구 테헤란로7길 21";
        assertThat(keyword("푸른솔").matchesKeyword(name, address)).isTrue();        // 이름
        assertThat(keyword("테헤란로").matchesKeyword(name, address)).isTrue();      // 주소
        assertThat(keyword("강남구").matchesKeyword(name, address)).isTrue();        // 주소 속 구 이름
        assertThat(keyword("역삼 푸른솔").matchesKeyword(name, address)).isTrue();   // 띄어쓰기 무시
        assertThat(keyword("마포구").matchesKeyword(name, address)).isFalse();       // 둘 다 없음
        assertThat(keyword("테헤란로").matchesKeyword(name, null)).isFalse();        // 주소 없는 도서관
    }
}