package com.mercury.backend.library.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.mercury.backend.library.domain.Library;

public interface LibraryRepository extends JpaRepository<Library, Long> {

    // 숨김(active = FALSE)이 아닌 도서관 하나. 구(district)도 같이 가져옴(@EntityGraph) → 구 이름 꺼낼 때 쿼리가 또 안 나감
    @EntityGraph(attributePaths = "district")
    Optional<Library> findByIdAndActiveTrue(Long id);
}