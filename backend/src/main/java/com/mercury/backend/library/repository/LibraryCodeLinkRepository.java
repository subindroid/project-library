package com.mercury.backend.library.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;

import com.mercury.backend.library.domain.ExternalSource;
import com.mercury.backend.library.domain.LibraryCodeLink;
import com.mercury.backend.library.domain.LinkStatus;

public interface LibraryCodeLinkRepository extends JpaRepository<LibraryCodeLink, Long> {

    // 이 도서관에 (D4L 또는 NLK) + CONFIRMED 연결이 하나라도 있나 = 소장 조회 가능 (ERD 4-5 아래 표)
    boolean existsByLibraryIdAndSourceInAndStatus(Long libraryId, Collection<ExternalSource> sources, LinkStatus status);
    
    // [5.2b] 한 출처(SEOUL)의 연결 줄 전부 + 도서관도 같이 (수집 때 한 번에 읽어서 일련번호로 찾음, 약 1,316줄)
    @EntityGraph(attributePaths = "library")
    List<LibraryCodeLink> findAllBySource(ExternalSource source);
}