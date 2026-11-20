package com.mercury.backend.library.repository;

import java.time.LocalDate;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mercury.backend.library.domain.Holiday;

public interface HolidayRepository extends JpaRepository<Holiday, LocalDate> {
    /* [6.4] 그 해 공휴일 전부 지우기 (다시 넣기 전에, 규칙 H5) */
    @Modifying
    @Query("DELETE FROM Holiday h WHERE h.holidayDate BETWEEN :start AND :end")
    void deleteBetween(@Param("start") LocalDate start, @Param("end") LocalDate end);
}
