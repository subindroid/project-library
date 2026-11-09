package com.mercury.backend.library.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mercury.backend.library.domain.LibraryHours;

public interface LibraryHoursRepository extends JpaRepository<LibraryHours, Long> {
}
