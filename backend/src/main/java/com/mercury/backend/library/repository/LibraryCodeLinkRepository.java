package com.mercury.backend.library.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mercury.backend.library.domain.LibraryCodeLink;

public interface LibraryCodeLinkRepository extends JpaRepository<LibraryCodeLink, Long> {
}
