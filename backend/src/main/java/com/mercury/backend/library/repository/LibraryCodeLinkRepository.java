package com.mercury.backend.library.repository;

import java.util.Collection;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mercury.backend.library.domain.ExternalSource;
import com.mercury.backend.library.domain.LibraryCodeLink;
import com.mercury.backend.library.domain.LinkStatus;

public interface LibraryCodeLinkRepository extends JpaRepository<LibraryCodeLink, Long> {

    // 이 도서관에 (D4L 또는 NLK) + CONFIRMED 연결이 하나라도 있나 = 소장 조회 가능 (ERD 4-5 아래 표)
    boolean existsByLibraryIdAndSourceInAndStatus(Long libraryId, Collection<ExternalSource> sources, LinkStatus status);
}