package com.mercury.backend.readinglog.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mercury.backend.readinglog.domain.ForbiddenWord;

public interface ForbiddenWordRepository extends JpaRepository<ForbiddenWord, Integer> {
}