package com.mercury.backend.library.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mercury.backend.library.domain.ExternalSource;
import com.mercury.backend.library.domain.LibraryCodeLink;
import com.mercury.backend.library.domain.LinkStatus;
import com.mercury.backend.library.domain.ReviewReason;

public interface LibraryCodeLinkRepository extends JpaRepository<LibraryCodeLink, Long> {

    // 이 도서관에 (D4L 또는 NLK) + CONFIRMED 연결이 하나라도 있나 = 소장 조회 가능 (ERD 4-5 아래 표)
    boolean existsByLibraryIdAndSourceInAndStatus(Long libraryId, Collection<ExternalSource> sources, LinkStatus status);
    
    // [5.2b] 한 출처(SEOUL)의 연결 줄 전부 + 도서관도 같이 (수집 때 한 번에 읽어서 일련번호로 찾음, 약 1,316줄)
    @EntityGraph(attributePaths = "library")
    List<LibraryCodeLink> findAllBySource(ExternalSource source);

    // [6.5] 한 출처의 확인된(CONFIRMED) 연결 전부 (소장 조회: 정보나루 libCode → 우리 도서관 번호, 규칙 C3)
    List<LibraryCodeLink> findAllBySourceAndStatus(ExternalSource source, LinkStatus status);

    // [8.2] 한 도서관에 붙은 외부 코드 전부 (관리자 도서관 상세 API-ADM-06)
    List<LibraryCodeLink> findAllByLibraryIdOrderByIdAsc(Long libraryId);

    /*
     * [8.2] 코드 연결 '확인 필요' 목록 (API-ADM-10)
     * 확인 필요 = 후보(SUGGESTED) 이거나, 연결됐는데 사유(review_reason: CHANGED·MISSING)가 붙은 줄. 거절(REJECTED)은 뺌
     * source·reason이 null이면 그 조건은 안 씀. 도서관도 같이 읽음(나란히 비교용, 없으면 null)
     */
    @EntityGraph(attributePaths = "library")
    @Query("""
            select c from LibraryCodeLink c
            where c.status <> com.mercury.backend.library.domain.LinkStatus.REJECTED
              and (c.status = com.mercury.backend.library.domain.LinkStatus.SUGGESTED or c.reviewReason is not null)
              and (:source is null or c.source = :source)
              and (:reason is null or c.reviewReason = :reason)
            order by c.id
            """)
    Page<LibraryCodeLink> findNeedReview(@Param("source") ExternalSource source, @Param("reason") ReviewReason reason,
            Pageable pageable);

    // [8.2] 한 줄 + 도서관 (승인 처리 API-ADM-11)
    @EntityGraph(attributePaths = "library")
    Optional<LibraryCodeLink> findWithLibraryById(Long id);

    // [8.2] 이 도서관에 같은 출처의 다른 줄이 이미 붙어 있나 (UQ(library_id, source) 미리 확인)
    boolean existsByLibraryIdAndSourceAndIdNot(Long libraryId, ExternalSource source, Long id);

    // [8.2] 대시보드 "코드 연결 확인 필요" 수 (findNeedReview와 같은 기준)
    @Query("""
            select count(c) from LibraryCodeLink c
            where c.status <> com.mercury.backend.library.domain.LinkStatus.REJECTED
              and (c.status = com.mercury.backend.library.domain.LinkStatus.SUGGESTED or c.reviewReason is not null)
            """)
    long countNeedReview();
}
