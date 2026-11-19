package com.mercury.backend.library.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mercury.backend.library.domain.LibraryHours;

public interface LibraryHoursRepository extends JpaRepository<LibraryHours, Long> {

    // 한 도서관의 운영 구간 전부, 요일 → 구간 순서로 (library.id로 찾음)
    List<LibraryHours> findByLibraryIdOrderByWeekdayAscPeriodAsc(Long libraryId);

    // 도서관 여러 곳의 운영 구간 한 번에 (즐겨찾기 목록, 5.7)
    List<LibraryHours> findByLibraryIdInOrderByWeekdayAscPeriodAsc(Collection<Long> libraryIds);
}