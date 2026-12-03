package com.mercury.backend.genre.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.mercury.backend.genre.domain.Genre;

public interface GenreRepository extends JpaRepository<Genre, Integer> {

    // [7.1] COMMON-01 마법사 버튼 순서대로 (순서가 같으면 번호 순)
    List<Genre> findAllByOrderBySortOrderAscIdAsc();

    // [8.3] ADM-14 이름이 이미 있나 (추가할 때 / 고칠 때는 나 말고)
    boolean existsByName(String name);

    boolean existsByNameAndIdNot(String name, Integer id);

    // [8.3] ADM-14 순서를 안 보내고 추가하면 맨 뒤(가장 큰 순서 + 1). 장르가 하나도 없으면 0
    @Query("select coalesce(max(g.sortOrder), 0) from Genre g")
    int findMaxSortOrder();
}
