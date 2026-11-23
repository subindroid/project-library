package com.mercury.backend.event.repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mercury.backend.event.domain.Event;

public interface EventRepository extends JpaRepository<Event, Long> {

    // 이번에 받은 행사 중 이미 있는 것 한 번에 (E7)
    List<Event> findBySourceKeyIn(Collection<String> sourceKeys);

    // 끝난 지 오래된 행사 지우기 (규칙 7장: 끝난 지 90일). manual_override 행사도 같이
    @Modifying
    @Query("delete from Event e where e.endDate < :before")
    int deleteEndedBefore(@Param("before") LocalDate before);
}