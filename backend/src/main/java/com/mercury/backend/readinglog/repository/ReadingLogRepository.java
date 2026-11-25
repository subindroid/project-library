package com.mercury.backend.readinglog.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mercury.backend.readinglog.domain.ReadingLog;

public interface ReadingLogRepository extends JpaRepository<ReadingLog, Long> {

    // [6.5] 이 책 평균 별점 (기록이 없으면 null). 별점은 리뷰 글이 없어도 셈
    @Query("select avg(r.rating) from ReadingLog r where r.isbn13 = :isbn13")
    Double averageRating(@Param("isbn13") String isbn13);

    // [6.5] 이 책 리뷰 수 (리뷰 글이 있는 기록만, 화면 "리뷰 N개")
    long countByIsbn13AndReviewIsNotNull(String isbn13);

    // [6.5] 내 기록 (member.id로 찾음 = member_id 칸)
    Optional<ReadingLog> findByMemberIdAndIsbn13(Long memberId, String isbn13);

    // [6.5] 최신 리뷰 3개 + 쓴 회원(@EntityGraph로 같이 읽음 → 줄마다 회원 쿼리가 또 안 나감)
    @EntityGraph(attributePaths = "member")
    List<ReadingLog> findTop3ByIsbn13AndReviewIsNotNullOrderByCreatedAtDescIdDesc(String isbn13);

    // [6.6] 같은 책이 이미 내 서재에 있나 (LOG-02 중복 409를 카카오 부르기 전에 먼저 확인)
    boolean existsByMemberIdAndIsbn13(Long memberId, String isbn13);

    // [6.6] 내 기록 하나 (LOG-03·04). 번호가 맞아도 남의 기록이면 비어 있음 → 404
    Optional<ReadingLog> findByIdAndMemberId(Long id, Long memberId);

    // [6.6] LOG-01 내 서재: 최근에 읽은 것부터 (같은 시각이면 번호 큰 것 = 나중에 넣은 것 먼저)
    Page<ReadingLog> findByMemberIdOrderByCreatedAtDescIdDesc(Long memberId, Pageable pageable);

    // [6.6] 내 서재 권수 (LOG-01 size=0, /api/me의 library.readingCount)
    long countByMemberId(Long memberId);

    // [6.6] 내가 준 별점 평균 (/api/me의 library.ratingAverage). 기록이 없으면 null
    @Query("select avg(r.rating) from ReadingLog r where r.member.id = :memberId")
    Double averageRatingByMember(@Param("memberId") Long memberId);
}
