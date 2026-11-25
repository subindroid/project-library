package com.mercury.backend.library.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.mercury.backend.library.domain.Library;

public interface LibraryRepository extends JpaRepository<Library, Long> {

    // 숨김(active = FALSE)이 아닌 도서관 하나. 구(district)도 같이 가져옴(@EntityGraph) → 구 이름 꺼낼 때 쿼리가 또 안 나감
    @EntityGraph(attributePaths = "district")
    Optional<Library> findByIdAndActiveTrue(Long id);

    // 숨김이 아닌 도서관 전부 + 구 (목록·마커 조건 검사용, 약 1,338곳)
    @EntityGraph(attributePaths = "district")
    List<Library> findAllByActiveTrue();

    // [6.5] 이 번호들 중 숨김이 아닌 도서관 + 구 (소장 도서관 목록)
    @EntityGraph(attributePaths = "district")
    List<Library> findAllByIdInAndActiveTrue(Collection<Long> ids);
}