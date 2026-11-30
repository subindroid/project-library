package com.mercury.backend.event.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.mercury.backend.event.domain.Event;
import com.mercury.backend.event.domain.EventValues;
import com.mercury.backend.event.domain.MatchStatus;
import com.mercury.backend.event.dto.NewEventGroup;
import com.mercury.backend.event.repository.EventRepository;
import com.mercury.backend.library.domain.Library;
import com.mercury.backend.library.service.LibraryFixtures;

/* [7.5] 4단계: NOTI-01에 쓸 새 행사를 도서관별로 묶기, 알렸다고 표시 */
class NewEventServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 1);
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 1, 5, 20);

    private final EventRepository eventRepository = mock(EventRepository.class);
    private final NewEventService service = new NewEventService(eventRepository);

    private static Event event(long id, String title, LocalDate start, Library library) {
        EventValues v = new EventValues(title, "장소", null, null, start, start.plusDays(1), null, null, null, null,
                null, null, null, null);
        Event e = Event.create("C" + id, v, library, MatchStatus.MATCHED, false, NOW);
        ReflectionTestUtils.setField(e, "id", id);
        return e;
    }

    @Test
    void 도서관별로_묶고_행사는_시작일_순() {
        Library a = LibraryFixtures.library(12L, "성미산작은도서관");
        Library b = LibraryFixtures.library(3L, "마포중앙도서관");
        when(eventRepository.findByNotifiedAtIsNullAndMatchStatusAndHiddenFalseAndEndDateGreaterThanEqual(MatchStatus.MATCHED, TODAY))
                .thenReturn(List.of(
                        event(1, "작가와의 만남", TODAY.plusDays(9), a),
                        event(2, "그림책 읽기", TODAY.plusDays(2), a),
                        event(3, "독서 모임", TODAY.plusDays(5), b)));

        List<NewEventGroup> groups = service.findUnnotified(TODAY);

        assertThat(groups).extracting(NewEventGroup::libraryId).containsExactly(3L, 12L);   // 도서관 번호 순
        assertThat(groups.get(0).libraryName()).isEqualTo("마포중앙도서관");
        assertThat(groups.get(1).events()).extracting(NewEventGroup.Item::title)
                .containsExactly("그림책 읽기", "작가와의 만남");                             // 시작일 빠른 순
    }

    @Test
    void 새_행사가_없으면_빈_목록() {
        when(eventRepository.findByNotifiedAtIsNullAndMatchStatusAndHiddenFalseAndEndDateGreaterThanEqual(any(), any()))
                .thenReturn(List.of());

        assertThat(service.findUnnotified(TODAY)).isEmpty();
    }

    @Test
    void 표시는_받은_번호만_비었으면_DB를_안_부름() {
        when(eventRepository.markNotified(List.of(1L, 2L), NOW)).thenReturn(2);

        assertThat(service.markNotified(List.of(1L, 2L), NOW)).isEqualTo(2);
        assertThat(service.markNotified(List.of(), NOW)).isZero();
        verify(eventRepository, never()).markNotified(List.of(), NOW);
        verify(eventRepository).markNotified(anyCollection(), any());
    }
}
