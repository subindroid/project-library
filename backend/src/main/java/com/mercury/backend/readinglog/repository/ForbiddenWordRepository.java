package com.mercury.backend.readinglog.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mercury.backend.readinglog.domain.ForbiddenWord;

public interface ForbiddenWordRepository extends JpaRepository<ForbiddenWord, Integer> {

    // [8.3] ADM-21 추가 전에 이미 있나 (DB UQ uq_forbidden_word_word가 마지막으로 한 번 더 막아 줌)
    boolean existsByWord(String word);

    // [8.3] ADM-21 목록: 최근에 넣은 것 먼저, 글자 일부로 검색 (keyword가 null이면 전부)
    @Query("""
            select w from ForbiddenWord w
            where (:keyword is null or w.word like concat('%', :keyword, '%'))
            order by w.id desc
            """)
    Page<ForbiddenWord> adminSearch(@Param("keyword") String keyword, Pageable pageable);
}
