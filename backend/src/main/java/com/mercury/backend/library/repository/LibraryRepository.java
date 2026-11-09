package com.mercury.backend.library.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mercury.backend.library.domain.Library;

public interface LibraryRepository extends JpaRepository<Library, Long> {
}
