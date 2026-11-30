package com.mercury.backend.event.repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mercury.backend.event.domain.Event;
import com.mercury.backend.event.domain.MatchStatus;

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

    /*
     * [8.2] 관리자 행사 목록 (API-ADM-12): 숨긴 행사·끝난 행사도 나옴. 조건이 null이면 그 조건은 안 씀
     *  keyword = 제목 또는 장소 원문 일부 / feeUnknown = true면 요금 빈칸(free IS NULL)만
     *  from·to = 그 기간과 겹치는 행사 (끝나는 날 >= from, 시작일 <= to)
     * 시작일 늦은 것부터 (새 행사가 위)
     */
    @EntityGraph(attributePaths = "library")
    @Query("""
            select e from Event e
            where (:keyword is null
                   or e.title like concat('%', :keyword, '%')
                   or e.placeRaw like concat('%', :keyword, '%'))
              and (:matchStatus is null or e.matchStatus = :matchStatus)
              and (:feeUnknown = false or e.free is null)
              and (:libraryId is null or e.library.id = :libraryId)
              and (cast(:from as LocalDate) is null or e.endDate >= :from)
              and (cast(:to as LocalDate) is null or e.startDate <= :to)
              and (:hidden is null or e.hidden = :hidden)
            order by e.startDate desc, e.id desc
            """)
    Page<Event> adminSearch(@Param("keyword") String keyword, @Param("matchStatus") MatchStatus matchStatus,
            @Param("feeUnknown") boolean feeUnknown, @Param("libraryId") Long libraryId,
            @Param("from") LocalDate from, @Param("to") LocalDate to, @Param("hidden") Boolean hidden,
            Pageable pageable);

    // [8.2] 관리자 보정 (API-ADM-13): 숨긴 행사도 고칠 수 있어야 해서 hidden 조건 없음
    @EntityGraph(attributePaths = "library")
    Optional<Event> findWithLibraryById(Long id);

    // [8.2] 대시보드: 안 숨겼고 안 끝난 행사 중 미매칭 수 / 요금 빈칸 수
    long countByHiddenFalseAndEndDateGreaterThanEqualAndMatchStatus(LocalDate today, MatchStatus matchStatus);

    long countByHiddenFalseAndEndDateGreaterThanEqualAndFreeIsNull(LocalDate today);

    /*
     * [7.5] NOTI-01 알릴 새 행사: 아직 안 알렸고(notified_at NULL), 도서관에 연결됐고(MATCHED),
     * 안 숨겼고, 안 끝난 행사 + 도서관 (도서관 이름을 알림 제목에 써서 같이 읽음)
     * 첫 수집 때 들어온 행사는 수집이 이미 notified_at을 채워서 여기 안 나와요 (ERD 4-9)
     */
    @EntityGraph(attributePaths = "library")
    List<Event> findByNotifiedAtIsNullAndMatchStatusAndHiddenFalseAndEndDateGreaterThanEqual(
            MatchStatus matchStatus, LocalDate today);

    // [7.5] 알렸다고 표시 (다음 날 또 안 가게). 이미 표시된 행은 안 건드림
    @Modifying
    @Query("update Event e set e.notifiedAt = :now where e.id in :ids and e.notifiedAt is null")
    int markNotified(@Param("ids") Collection<Long> ids, @Param("now") LocalDateTime now);
}
