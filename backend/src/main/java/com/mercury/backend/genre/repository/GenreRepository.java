package com.mercury.backend.genre.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mercury.backend.genre.domain.Genre;

public interface GenreRepository extends JpaRepository<Genre, Integer> {

    // [7.1] COMMON-01 마법사 버튼 순서대로 (순서가 같으면 번호 순)
    List<Genre> findAllByOrderBySortOrderAscIdAsc();
}