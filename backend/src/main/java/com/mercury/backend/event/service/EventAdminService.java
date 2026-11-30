package com.mercury.backend.event.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.event.domain.Event;
import com.mercury.backend.event.domain.MatchStatus;
import com.mercury.backend.event.dto.EventEditRequest;
import com.mercury.backend.event.repository.EventRepository;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.library.domain.Library;
import com.mercury.backend.library.service.LibraryLookupService;

import lombok.RequiredArgsConstructor;

/*
 * [8.2] 관리자 행사 A3 (API-ADM-12·13, 요구사항 ADM-04)
 * event 표는 event 패키지만 만짐. 도서관은 LibraryLookupService 창구로 받아요 (6.1과 같은 방향 event → library)
 */
@Service
@RequiredArgsConstructor
public class EventAdminService {

    static final int MAX_SIZE = 100;

    private final EventRepository eventRepository;
    private final LibraryLookupService libraryLookupService;
    private final Clock clock;

    /* API-ADM-12 목록·검색 (조건 전부 없어도 됨) */
    @Transactional(readOnly = true)
    public Page<Event> search(String keyword, MatchStatus matchStatus, boolean feeUnknown, Long libraryId,
            LocalDate from, LocalDate to, Boolean hidden, int page, int size) {
        if (page < 0) {
            throw invalid("page");
        }
        if (size < 1 || size > MAX_SIZE) {
            throw invalid("size");
        }
        if (from != null && to != null && from.isAfter(to)) {
            throw invalid("from");
        }
        String trimmed = (keyword == null || keyword.isBlank()) ? null : keyword.strip();
        if (trimmed != null && trimmed.length() > 50) {
            throw invalid("keyword");
        }
        return eventRepository.adminSearch(trimmed, matchStatus, feeUnknown, libraryId, from, to, hidden,
                PageRequest.of(page, size));
    }

    /*
     * API-ADM-13 보정: 보낸 칸만 바꿈 (EventEditRequest.has)
     *  libraryId 숫자 → 그 도서관 연결(MATCHED), null → 연결 풀기(UNMATCHED). 숨긴·없는 도서관이면 404
     *  아무 칸도 안 보냈으면 400 (실수로 빈 요청)
     */
    @Transactional
    public Event edit(Long id, EventEditRequest req, Long adminId) {
        if (req.sent().isEmpty()) {
            throw invalid("body");
        }
        Event event = eventRepository.findWithLibraryById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.EVENT_NOT_FOUND));
        if (req.has("libraryId")) {
            event.correctLibrary(req.libraryId() == null ? null : activeLibrary(req.libraryId()));
        }
        if (req.has("title")) {
            event.correctTitle(req.title());
        }
        if (req.has("timeText")) {
            event.correctTimeRaw(req.timeText());
        }
        if (req.has("free")) {
            event.correctFree(req.free());
        }
        if (req.has("targetGroup")) {
            event.changeTargetGroup(req.targetGroup());
        }
        if (req.has("hidden")) {
            event.changeHidden(req.hidden());
        }
        event.touchByAdmin(adminId, LocalDateTime.now(clock));
        return event;
    }

    private Library activeLibrary(Long libraryId) {
        List<Library> found = libraryLookupService.findActiveByIds(List.of(libraryId));
        if (found.isEmpty()) {
            throw new BusinessException(ErrorCode.LIBRARY_NOT_FOUND);
        }
        return found.get(0);
    }

    private static BusinessException invalid(String field) {
        return new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", field));
    }

    /* [6단계] 대시보드: 안 끝난 행사 중 미매칭 수 */
    @Transactional(readOnly = true)
    public long countUnmatched() {
        return eventRepository.countByHiddenFalseAndEndDateGreaterThanEqualAndMatchStatus(LocalDate.now(clock),
                MatchStatus.UNMATCHED);
    }

    /* [6단계] 대시보드: 안 끝난 행사 중 요금 빈칸 수 */
    @Transactional(readOnly = true)
    public long countFeeUnknown() {
        return eventRepository.countByHiddenFalseAndEndDateGreaterThanEqualAndFreeIsNull(LocalDate.now(clock));
    }
}
