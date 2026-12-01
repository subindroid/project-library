package com.mercury.backend.event.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.event.domain.Event;
import com.mercury.backend.event.domain.MatchStatus;
import com.mercury.backend.event.dto.NewEventGroup;
import com.mercury.backend.event.repository.EventRepository;

import lombok.RequiredArgsConstructor;

/*
 * [7.5] NOTI-01 "관심 도서관 새 행사"에 쓸 행사 고르기·표시 (event 표는 event 패키지 service만 만져요)
 * 알림 쪽(notification의 EventPushService)이 ① 고르고 ② 표시하라고 불러요
 */
@Service
@RequiredArgsConstructor
public class NewEventService {

    private final EventRepository eventRepository;

    /*
     * ① 아직 안 알린 새 행사를 도서관별로 묶어서 (도서관 번호 작은 순, 행사는 시작일 빠른 순)
     * 예) [{libraryId: 12, libraryName: "OO도서관", events: [그림책 읽기(12/3), 작가와의 만남(12/10)]}, ...]
     */
    @Transactional(readOnly = true)
    public List<NewEventGroup> findUnnotified(LocalDate today) {
        List<Event> events = eventRepository
                .findByNotifiedAtIsNullAndMatchStatusAndHiddenFalseAndEndDateGreaterThanEqual(MatchStatus.MATCHED, today);

        Map<Long, List<Event>> byLibrary = new LinkedHashMap<>();
        events.stream()
                .filter(e -> e.getLibrary() != null)                   // MATCHED면 늘 있지만 혹시 몰라서
                .sorted(Comparator.comparing((Event e) -> e.getLibrary().getId())
                        .thenComparing(Event::getStartDate)
                        .thenComparing(Event::getId))
                .forEach(e -> byLibrary.computeIfAbsent(e.getLibrary().getId(), k -> new ArrayList<>()).add(e));

        List<NewEventGroup> groups = new ArrayList<>();
        for (List<Event> list : byLibrary.values()) {
            List<NewEventGroup.Item> items = list.stream()
                    .map(e -> new NewEventGroup.Item(e.getId(), e.getTitle(), e.getStartDate()))
                    .toList();
            groups.add(new NewEventGroup(list.get(0).getLibrary().getId(), list.get(0).getLibrary().getName(), items));
        }
        return groups;
    }

    /* ② 알렸다고 표시 (notified_at = 지금). 표시한 줄 수 */
    @Transactional
    public int markNotified(Collection<Long> eventIds, LocalDateTime now) {
        if (eventIds.isEmpty()) {
            return 0;
        }
        return eventRepository.markNotified(eventIds, now);
    }
}
