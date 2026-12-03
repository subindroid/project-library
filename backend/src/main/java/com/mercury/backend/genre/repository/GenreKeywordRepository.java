package com.mercury.backend.genre.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mercury.backend.genre.domain.GenreKeyword;

public interface GenreKeywordRepository extends JpaRepository<GenreKeyword, Integer> {

    // [7.1] COMMON-04·AI-02: 고른 장르들의 칩 전부, 칩 순서대로 (장르로 묶는 건 서비스가)
    List<GenreKeyword> findByGenreIdInOrderBySortOrderAscIdAsc(Collection<Integer> genreIds);

    // [8.3] ADM-14 한 장르의 칩 개수 (관리자 장르 응답의 keywordCount)
    int countByGenreId(Integer genreId);

    // [8.3] ADM-22 한 장르의 칩 전부 (칩 순서)
    List<GenreKeyword> findByGenreIdOrderBySortOrderAscIdAsc(Integer genreId);

    // [8.3] ADM-22 같은 장르에 같은 칩이 이미 있나 (DB UQ(genre_id, keyword)가 마지막으로 한 번 더 막음)
    boolean existsByGenreIdAndKeyword(Integer genreId, String keyword);

    boolean existsByGenreIdAndKeywordAndIdNot(Integer genreId, String keyword, Integer id);

    // [8.3] ADM-22 순서를 안 보내고 추가하면 그 장르 맨 뒤. 칩이 없으면 0
    @Query("select coalesce(max(k.sortOrder), 0) from GenreKeyword k where k.genreId = :genreId")
    int findMaxSortOrder(@Param("genreId") Integer genreId);
}
