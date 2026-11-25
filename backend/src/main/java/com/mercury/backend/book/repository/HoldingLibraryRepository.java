package com.mercury.backend.book.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mercury.backend.book.domain.HoldingLibrary;

public interface HoldingLibraryRepository extends JpaRepository<HoldingLibrary, Long> {

    // [6.5] 조회 한 번의 결과 도서관들
    List<HoldingLibrary> findByFetchId(Long fetchId);
}
