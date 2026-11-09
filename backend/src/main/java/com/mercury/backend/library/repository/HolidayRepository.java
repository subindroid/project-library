package com.mercury.backend.library.repository;

import java.time.LocalDate;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mercury.backend.library.domain.Holiday;

public interface HolidayRepository extends JpaRepository<Holiday, LocalDate> {
}
