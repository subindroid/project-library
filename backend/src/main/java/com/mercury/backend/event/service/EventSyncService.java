package com.mercury.backend.event.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.event.domain.Event;
import com.mercury.backend.event.dto.CollectedEvent;
import com.mercury.backend.event.dto.EventSyncResult;
import com.mercury.backend.event.repository.EventRepository;
import com.mercury.backend.library.service.LibraryLookupService;

import lombok.RequiredArgsConstructor;

/*
 * [6.1] 점검을 통과한 행사를 DB에 반영 (한 트랜잭션 = 중간에 실패하면 전부 없던 일)
 *  1) 끝난 지 90일 지난 행사 지우기 (규칙 7장. manual_override 행사도 같이)
 *  2) 도서관 연결 (E6, EventLibraryMatcher)
 *  3) source_key(cultcode)로 있으면 고치고, 없으면 넣기 (E7)
 *     manual_override = TRUE인 행은 통째로 건너뜀 (E8). hidden·target_group·notified_at은 원래 안 건드림
 *  4) 첫 수집(표가 비어 있었음)이면 새 행사에 notified_at = 지금 → 즐겨찾기 알림 수백 건 막기 (ERD 4-9)
 * 수집기(sync 패키지)가 부르고, event 표는 이 서비스만 만져요 (패키지 규칙)
 */
@Service
@RequiredArgsConstructor
public class EventSyncService {

    static final int KEEP_DAYS_AFTER_END = 90;

    private final EventRepository eventRepository;
    private final LibraryLookupService libraryLookupService;

    @Transactional
    public EventSyncResult apply(List<CollectedEvent> events, LocalDateTime now) {
        // 1) 오래된 행사 정리. @Modifying 쿼리라 바로 DELETE가 나가요
        int deletedOld = eventRepository.deleteEndedBefore(now.toLocalDate().minusDays(KEEP_DAYS_AFTER_END));

        boolean firstRun = eventRepository.count() == 0;
        EventLibraryMatcher matcher = new EventLibraryMatcher(libraryLookupService.findActiveLibraries());

        // 이번에 받은 행사 중 이미 있는 것 한 번에 (줄마다 SELECT 하면 수백 번)
        Map<String, Event> existing = eventRepository
                .findBySourceKeyIn(events.stream().map(CollectedEvent::sourceKey).toList())
                .stream()
                .collect(Collectors.toMap(Event::getSourceKey, Function.identity()));

        int inserted = 0, updated = 0, unchanged = 0, skippedManual = 0;
        int matched = 0, unmatched = 0, notNeeded = 0;
        for (CollectedEvent c : events) {
            Event event = existing.get(c.sourceKey());
            if (event != null && event.isManualOverride()) {
                skippedManual++; // E8
                continue;
            }
            // (후) 맨 앞에 제목을 넘겨요. EventValues 레코드에 title()이 원래 있어요
            EventLibraryMatcher.Match m = matcher.match(c.values().title(), c.values().placeRaw(), c.values().lat(),
                    c.values().lng());
            switch (m.status()) {
                case MATCHED -> matched++;
                case UNMATCHED -> unmatched++;
                case NOT_NEEDED -> notNeeded++;
            }
            if (event == null) {
                eventRepository.save(Event.create(c.sourceKey(), c.values(), m.library(), m.status(), firstRun, now));
                inserted++;
            } else if (event.updateBySync(c.values(), m.library(), m.status(), now)) {
                updated++; // 바뀐 칸은 트랜잭션 끝에 UPDATE (dirty checking)
            } else {
                unchanged++;
            }
        }
        return new EventSyncResult(inserted, updated, unchanged, skippedManual, matched, unmatched, notNeeded,
                deletedOld, firstRun);
    }
}