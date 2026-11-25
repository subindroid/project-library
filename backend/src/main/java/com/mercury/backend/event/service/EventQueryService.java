package com.mercury.backend.event.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.event.domain.Event;
import com.mercury.backend.event.domain.EventKind;
import com.mercury.backend.event.domain.EventStatus;
import com.mercury.backend.event.domain.FeeFilter;
import com.mercury.backend.event.domain.TargetGroup;
import com.mercury.backend.event.dto.EventDetailResponse;
import com.mercury.backend.event.dto.EventItemResponse;
import com.mercury.backend.event.dto.EventSearchCondition;
import com.mercury.backend.event.repository.EventRepository;
import com.mercury.backend.global.common.PageResponse;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

/*
 * [6.3] 행사 조회 (읽기 전용): 목록 EVT-01, 상세 EVT-02, 도서관 상세의 예정 행사(LIB-03 upcomingEvents)
 * 행사가 50건 안팎이라(11/22 수집) DB에서 "숨김 아님 + 안 끝남"만 읽고 칩 조건은 자바에서 걸러요
 * → 행사/프로그램(기간 계산)·대상(규칙 계산)처럼 DB 칸에 없는 값으로도 쉽게 거를 수 있어요 [제안]
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EventQueryService {

    static final int DEFAULT_SIZE = 20;
    static final int MAX_SIZE = 100;

    private final EventRepository eventRepository;
    private final Clock clock;

    /* API-EVT-01 행사 목록 */
    public PageResponse<EventItemResponse> getEvents(EventSearchCondition c) {
        EventKind kind = c.kind() == null ? EventKind.EVENT : c.kind();
        EventStatus status = c.status() == null ? EventStatus.ONGOING : c.status();
        int page = c.page() == null ? 0 : c.page();
        int size = c.size() == null ? DEFAULT_SIZE : c.size();
        if (page < 0) {
            throw invalid("page");
        }
        if (size < 0 || size > MAX_SIZE) {
            throw invalid("size");
        }

        LocalDate today = LocalDate.now(clock);
        List<Event> found = eventRepository.findByHiddenFalseAndEndDateGreaterThanEqual(today).stream()
                .filter(e -> e.kind() == kind)
                .filter(e -> matchesStatus(e, status, today))
                .filter(e -> matchesTarget(e, c.target()))
                .filter(e -> matchesFee(e, c.fee()))
                .filter(e -> c.libraryId() == null
                        || (e.getLibrary() != null && c.libraryId().equals(e.getLibrary().getId())))
                .sorted(comparator(status))
                .toList();

        int start = (int) Math.min((long) page * size, found.size());     // 이 페이지 첫 줄
        int end = Math.min(start + size, found.size());
        List<EventItemResponse> items = found.subList(start, end).stream().map(EventItemResponse::from).toList();
        return new PageResponse<>(items, page, size, found.size());
    }

    /* API-EVT-02 행사 상세. 숨긴 행사·없는 번호는 404 (끝난 행사는 열림) */
    public EventDetailResponse getEvent(Long id) {
        Event event = eventRepository.findByIdAndHiddenFalse(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.EVENT_NOT_FOUND));
        return EventDetailResponse.from(event);
    }

    /*
     * LIB-03 도서관 상세의 "예정 행사" 전부 (S3, [더보기]는 EVT-01 ?libraryId=)
     * 안 끝난 행사(진행 중 + 진행 예정), 행사·프로그램 둘 다, 시작일 빠른 순 [제안]
     * 앞 3개만 보여 주는 건 컨트롤러가 함. 전부 돌려주는 이유 = 전체 수(upcomingEventCount)도 같이 주려고 [11/24 승은 리뷰]
     */
    public List<EventItemResponse> getUpcomingAtLibrary(Long libraryId) {
        LocalDate today = LocalDate.now(clock);
        return eventRepository.findByHiddenFalseAndEndDateGreaterThanEqual(today).stream()
                .filter(e -> e.getLibrary() != null && libraryId.equals(e.getLibrary().getId()))
                .sorted(Comparator.comparing(Event::getStartDate).thenComparing(Event::getEndDate)
                        .thenComparing(Event::getId))
                .map(EventItemResponse::from)
                .toList();
    }

    static boolean matchesStatus(Event e, EventStatus status, LocalDate today) {
        if (status == EventStatus.ONGOING) {
            return !e.getStartDate().isAfter(today) && !e.getEndDate().isBefore(today);   // 시작일 ≤ 오늘 ≤ 끝나는 날
        }
        return e.getStartDate().isAfter(today);                                            // 시작일 > 오늘
    }

    /* 어린이를 고르면 CHILD·BOTH, 성인을 고르면 ADULT·BOTH. 안 고르거나 BOTH면 전체 */
    static boolean matchesTarget(Event e, TargetGroup target) {
        if (target == null || target == TargetGroup.BOTH) {
            return true;
        }
        TargetGroup group = e.effectiveTargetGroup();
        return group == target || group == TargetGroup.BOTH;
    }

    /* 무료 = free TRUE, 유료 = free FALSE. 요금 빈칸(null)은 어느 칩에도 안 나옴 */
    static boolean matchesFee(Event e, FeeFilter fee) {
        if (fee == null) {
            return true;
        }
        return fee == FeeFilter.FREE ? Boolean.TRUE.equals(e.getFree()) : Boolean.FALSE.equals(e.getFree());
    }

    /* 진행 중 = 끝나는 날 빠른 순, 진행 예정 = 시작일 빠른 순. 같으면 번호 순 */
    static Comparator<Event> comparator(EventStatus status) {
        Comparator<Event> first = status == EventStatus.ONGOING
                ? Comparator.comparing(Event::getEndDate)
                : Comparator.comparing(Event::getStartDate);
        return first.thenComparing(Event::getId);
    }

    private static BusinessException invalid(String field) {
        return new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", field));
    }
}