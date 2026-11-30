package com.mercury.backend.event.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.test.util.ReflectionTestUtils;

import com.mercury.backend.event.domain.Event;
import com.mercury.backend.event.domain.EventValues;
import com.mercury.backend.event.domain.MatchStatus;
import com.mercury.backend.event.domain.TargetGroup;
import com.mercury.backend.event.dto.EventEditRequest;
import com.mercury.backend.event.repository.EventRepository;
import com.mercury.backend.global.config.TimeConfig;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.library.domain.Library;
import com.mercury.backend.library.repository.LibraryCodeLinkRepository;
import com.mercury.backend.library.repository.LibraryRepository;
import com.mercury.backend.library.service.LibraryFixtures;
import com.mercury.backend.library.service.LibraryLookupService;

import tools.jackson.databind.json.JsonMapper;

/*
 * [8.2] API-ADM-12·13 관리자 행사 목록·보정
 * 가짜는 저장소(인터페이스)만. LibraryLookupService는 진짜(가짜 저장소를 넣어서)
 */
class EventAdminServiceTest {

    private static final Long ADMIN = 1L;
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 1, 10, 0);

    private final EventRepository eventRepository = mock(EventRepository.class);
    private final LibraryRepository libraryRepository = mock(LibraryRepository.class);
    private final EventAdminService service = new EventAdminService(eventRepository,
            new LibraryLookupService(libraryRepository, mock(LibraryCodeLinkRepository.class)),
            Clock.fixed(NOW.atZone(TimeConfig.SEOUL).toInstant(), TimeConfig.SEOUL));
    private final JsonMapper mapper = JsonMapper.builder().build();

    /* 수집이 넣은 미매칭 행사 하나 (요금 확인 필요, 대상 원문 "초등학생") */
    private Event saved(Long id) {
        EventValues v = new EventValues("그림책 읽어주기", "성미산 도서관 2층", null, null, LocalDate.of(2026, 12, 5),
                LocalDate.of(2026, 12, 5), "10:00~11:00", "초등학생", null, null, "교육/체험", null, null, null);
        Event e = Event.create("C1234", v, null, MatchStatus.UNMATCHED, false, NOW.minusDays(1));
        ReflectionTestUtils.setField(e, "id", id);
        when(eventRepository.findWithLibraryById(id)).thenReturn(Optional.of(e));
        return e;
    }

    private EventEditRequest body(String json) {
        return EventEditRequest.from(mapper.readTree(json));
    }

    @Test
    @SuppressWarnings("unchecked")
    void 도서관을_연결하면_MATCHED_수집이_안_덮어씀() {
        Event e = saved(5L);
        Library lib = LibraryFixtures.library(12L, "성미산작은도서관");
        when(libraryRepository.findAllByIdInAndActiveTrue(any(Collection.class))).thenReturn(List.of(lib));

        service.edit(5L, body("""
                { "libraryId": 12 }
                """), ADMIN);

        assertThat(e.getLibrary()).isSameAs(lib);
        assertThat(e.getMatchStatus()).isEqualTo(MatchStatus.MATCHED);
        assertThat(e.isManualOverride()).isTrue();
        assertThat(e.getUpdatedBy()).isEqualTo(ADMIN);
        assertThat(e.getUpdatedAt()).isEqualTo(NOW);
    }

    @Test
    @SuppressWarnings("unchecked")
    void 숨긴_도서관이나_없는_도서관은_404() {
        saved(5L);
        when(libraryRepository.findAllByIdInAndActiveTrue(any(Collection.class))).thenReturn(List.of());

        assertThatThrownBy(() -> service.edit(5L, body("""
                { "libraryId": 999 }
                """), ADMIN))
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(ErrorCode.LIBRARY_NOT_FOUND);
    }

    @Test
    void 요금을_고치고_다시_확인필요로_되돌리기() {
        Event e = saved(5L);

        service.edit(5L, body("""
                { "free": true }
                """), ADMIN);
        assertThat(e.getFree()).isTrue();

        service.edit(5L, body("""
                { "free": null }
                """), ADMIN);
        assertThat(e.getFree()).isNull();
    }

    @Test
    void 대상은_고치고_null이면_규칙으로_되돌린다() {
        Event e = saved(5L);
        assertThat(e.effectiveTargetGroup()).isEqualTo(TargetGroup.CHILD);   // "초등학생" → 규칙상 어린이

        service.edit(5L, body("""
                { "targetGroup": "BOTH" }
                """), ADMIN);
        assertThat(e.effectiveTargetGroup()).isEqualTo(TargetGroup.BOTH);
        assertThat(e.isManualOverride()).isFalse();                          // 대상만 고치면 수집은 그대로 [제안]

        service.edit(5L, body("""
                { "targetGroup": null }
                """), ADMIN);
        assertThat(e.getTargetGroup()).isNull();
        assertThat(e.effectiveTargetGroup()).isEqualTo(TargetGroup.CHILD);
    }

    @Test
    void 안_보낸_칸은_그대로() {
        Event e = saved(5L);

        service.edit(5L, body("""
                { "hidden": true }
                """), ADMIN);

        assertThat(e.isHidden()).isTrue();
        assertThat(e.getTitle()).isEqualTo("그림책 읽어주기");
        assertThat(e.getFree()).isNull();
        assertThat(e.isManualOverride()).isFalse();
    }

    @Test
    void 제목_시간을_고치면_수집이_안_덮어씀() {
        Event e = saved(5L);

        service.edit(5L, body("""
                { "title": "겨울 그림책 읽어주기", "timeText": "토 10:00~11:00" }
                """), ADMIN);

        assertThat(e.getTitle()).isEqualTo("겨울 그림책 읽어주기");
        assertThat(e.getTimeRaw()).isEqualTo("토 10:00~11:00");
        assertThat(e.isManualOverride()).isTrue();
    }

    @Test
    void 빈_요청은_400_없는_행사는_404() {
        assertThatThrownBy(() -> service.edit(5L, body("{}"), ADMIN))
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_INPUT);
        when(eventRepository.findWithLibraryById(77L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.edit(77L, body("""
                { "hidden": true }
                """), ADMIN))
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(ErrorCode.EVENT_NOT_FOUND);
    }

    @Test
    void 목록_조건을_정리해서_보낸다() {
        when(eventRepository.adminSearch(any(), any(), anyBoolean(), any(), any(), any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of()));

        service.search("  ", MatchStatus.UNMATCHED, true, null, null, null, null, 0, 20);

        verify(eventRepository).adminSearch(isNull(), eq(MatchStatus.UNMATCHED), eq(true), isNull(), isNull(),
                isNull(), isNull(), any());
    }

    @Test
    void 기간이_거꾸로면_400() {
        assertThatThrownBy(() -> service.search(null, null, false, null, LocalDate.of(2026, 12, 31),
                LocalDate.of(2026, 12, 1), null, 0, 20))
                .isInstanceOf(BusinessException.class);
    }
}
