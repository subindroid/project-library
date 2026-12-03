package com.mercury.backend.genre.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mercury.backend.genre.domain.GenreKeyword;

public interface GenreKeywordRepository extends JpaRepository<GenreKeyword, Integer> {

    // [7.1] COMMON-04·AI-02: 고른 장르들의 칩 전부, 칩 순서대로 (장르로 묶는 건 서비스가)
    List<GenreKeyword> findByGenreIdInOrderBySortOrderAscIdAsc(Collection<Integer> genreIds);

    // [8.3] ADM-14 한 장르의 칩 개수 (관리자 장르 응답의 keywordCount)
    int countByGenreId(Integer genreId);
}
