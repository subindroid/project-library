package com.mercury.backend.event.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Constructor;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.mercury.backend.event.domain.Event;
import com.mercury.backend.event.domain.EventStatus;
import com.mercury.backend.event.domain.EventValues;
import com.mercury.backend.event.domain.FeeFilter;
import com.mercury.backend.event.domain.MatchStatus;
import com.mercury.backend.event.domain.TargetGroup;
import com.mercury.backend.event.dto.EventItemResponse;
import com.mercury.backend.library.domain.Library;

/* [6.3] 행사 목록 칩 규칙 (DB 없이 행사 몇 개만 만들어서 확인) */
class EventQueryRuleTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 23);

    @Test
    void 진행중은_오늘이_기간_안() {
        assertThat(EventQueryService.matchesStatus(event(1L, TODAY, TODAY, null, null), EventStatus.ONGOING, TODAY))
                .isTrue();                                                          // 오늘 시작·오늘 끝
        assertThat(EventQueryService.matchesStatus(event(2L, TODAY.plusDays(1), TODAY.plusDays(3), null, null),
                EventStatus.ONGOING, TODAY)).isFalse();                             // 내일 시작
    }

    @Test
    void 진행예정은_시작일이_내일부터() {
        assertThat(EventQueryService.matchesStatus(event(1L, TODAY, TODAY.plusDays(3), null, null),
                EventStatus.UPCOMING, TODAY)).isFalse();                            // 오늘 시작 = 진행 중
        assertThat(EventQueryService.matchesStatus(event(2L, TODAY.plusDays(1), TODAY.plusDays(3), null, null),
                EventStatus.UPCOMING, TODAY)).isTrue();
    }

    @Test
    void 어린이를_고르면_어린이와_둘다() {
        Event child = event(1L, TODAY, TODAY, "초등학생", null);
        Event adult = event(2L, TODAY, TODAY, "성인", null);
        Event both = event(3L, TODAY, TODAY, "누구나", null);
        Event unknown = event(4L, TODAY, TODAY, "가족 단위", null);            // 규칙에 없는 말 → BOTH로 봄
        assertThat(Stream.of(child, adult, both, unknown)
                .filter(e -> EventQueryService.matchesTarget(e, TargetGroup.CHILD)).map(Event::getId))
                .containsExactly(1L, 3L, 4L);
    }

    @Test
    void 관리자가_고친_대상이_먼저() {
        Event e = event(1L, TODAY, TODAY, "초등학생", null);
        ReflectionTestUtils.setField(e, "targetGroup", TargetGroup.ADULT);
        assertThat(EventQueryService.matchesTarget(e, TargetGroup.CHILD)).isFalse();
        assertThat(EventQueryService.matchesTarget(e, TargetGroup.ADULT)).isTrue();
    }

    @Test
    void 요금_빈칸은_무료에도_유료에도_안_나옴() {
        Event free = event(1L, TODAY, TODAY, null, true);
        Event paid = event(2L, TODAY, TODAY, null, false);
        Event unknown = event(3L, TODAY, TODAY, null, null);
        List<Event> all = List.of(free, paid, unknown);
        assertThat(all.stream().filter(e -> EventQueryService.matchesFee(e, FeeFilter.FREE)).map(Event::getId))
                .containsExactly(1L);
        assertThat(all.stream().filter(e -> EventQueryService.matchesFee(e, FeeFilter.PAID)).map(Event::getId))
                .containsExactly(2L);
        assertThat(all.stream().filter(e -> EventQueryService.matchesFee(e, null))).hasSize(3);
    }

    @Test
    void 진행중은_끝나는날_순_진행예정은_시작일_순() {
        Event a = event(1L, TODAY.minusDays(5), TODAY.plusDays(9), null, null);
        Event b = event(2L, TODAY.minusDays(1), TODAY.plusDays(2), null, null);
        Event c = event(3L, TODAY.minusDays(3), TODAY.plusDays(2), null, null);     // b와 끝나는 날 같음 → 번호 순
        assertThat(Stream.of(a, b, c).sorted(EventQueryService.comparator(EventStatus.ONGOING)).map(Event::getId))
                .containsExactly(2L, 3L, 1L);
        assertThat(Stream.of(a, b, c).sorted(EventQueryService.comparator(EventStatus.UPCOMING)).map(Event::getId))
                .containsExactly(1L, 3L, 2L);
    }

    @Test
    void 숨긴_도서관이면_도서관_칸은_비움() {
        Event e = event(1L, TODAY, TODAY, null, null);
        Library hidden = library(7L, "숨긴도서관", false);
        ReflectionTestUtils.setField(e, "library", hidden);
        EventItemResponse item = EventItemResponse.from(e);
        assertThat(item.libraryId()).isNull();
        assertThat(item.libraryName()).isNull();
        assertThat(item.place()).isEqualTo("어딘가 강당");                          // 장소 원문은 그대로

        ReflectionTestUtils.setField(hidden, "active", true);
        assertThat(EventItemResponse.from(e).libraryId()).isEqualTo(7L);
    }

    private static Event event(Long id, LocalDate start, LocalDate end, String target, Boolean free) {
        EventValues v = new EventValues("행사" + id, "어딘가 강당", null, null, start, end, "10:00~12:00", target, free,
                null, "강좌", null, null, null);
        Event e = Event.create("C" + id, v, null, MatchStatus.NOT_NEEDED, false, LocalDateTime.of(2026, 11, 22, 5, 0));
        ReflectionTestUtils.setField(e, "id", id);
        return e;
    }

    private static Library library(Long id, String name, boolean active) {
        try {
            Constructor<Library> c = Library.class.getDeclaredConstructor();   // 엔티티 기본 생성자는 protected
            c.setAccessible(true);
            Library library = c.newInstance();
            ReflectionTestUtils.setField(library, "id", id);
            ReflectionTestUtils.setField(library, "name", name);
            ReflectionTestUtils.setField(library, "active", active);
            return library;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
