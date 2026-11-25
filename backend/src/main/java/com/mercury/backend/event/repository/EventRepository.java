package com.mercury.backend.event.repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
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

    // [6.3] 숨기지 않았고 아직 안 끝난 행사 전부 + 도서관 (목록 EVT-01. 약 50건이라 한 번에 읽고 자바에서 거름)
    @EntityGraph(attributePaths = "library")
    List<Event> findByHiddenFalseAndEndDateGreaterThanEqual(LocalDate today);

    // [6.3] 상세 EVT-02 (끝난 행사도 열림, 숨긴 행사는 없음 취급)
    @EntityGraph(attributePaths = "library")
    Optional<Event> findByIdAndHiddenFalse(Long id);
}