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

    /*
     * [6.6] BOOK-04 리뷰 전체 3가지 정렬. 리뷰 글이 있는 기록만 + 쓴 회원을 같이 읽음(@EntityGraph)
     * "내 리뷰를 맨 위에": order by 맨 앞의 case 식이 내 것은 0, 남의 것은 1을 줘서 내 것이 먼저 와요
     *   → 페이지를 나눠도 내 리뷰는 0쪽 맨 위에 딱 한 번만 나와요
     *   (비교) 내 리뷰를 따로 읽어 목록 앞에 붙이면, 1쪽부터는 한 칸씩 밀려서 계산이 복잡해져요
     * countQuery: 전체 개수 세는 쿼리를 따로 적어 줌 (정렬은 개수와 상관없어서 뺌)
     */
    String REVIEWS_OF_BOOK = "select r from ReadingLog r where r.isbn13 = :isbn13 and r.review is not null ";
    String COUNT_REVIEWS_OF_BOOK =
            "select count(r) from ReadingLog r where r.isbn13 = :isbn13 and r.review is not null";
    String MINE_FIRST = "order by case when r.member.id = :memberId then 0 else 1 end, ";

    @EntityGraph(attributePaths = "member")
    @Query(value = REVIEWS_OF_BOOK + MINE_FIRST + "r.createdAt desc, r.id desc",
            countQuery = COUNT_REVIEWS_OF_BOOK)
    Page<ReadingLog> findReviewsLatest(@Param("isbn13") String isbn13, @Param("memberId") Long memberId,
            Pageable pageable);

    @EntityGraph(attributePaths = "member")
    @Query(value = REVIEWS_OF_BOOK + MINE_FIRST + "r.rating desc, r.createdAt desc, r.id desc",
            countQuery = COUNT_REVIEWS_OF_BOOK)
    Page<ReadingLog> findReviewsRatingHigh(@Param("isbn13") String isbn13, @Param("memberId") Long memberId,
            Pageable pageable);

    @EntityGraph(attributePaths = "member")
    @Query(value = REVIEWS_OF_BOOK + MINE_FIRST + "r.rating asc, r.createdAt desc, r.id desc",
            countQuery = COUNT_REVIEWS_OF_BOOK)
    Page<ReadingLog> findReviewsRatingLow(@Param("isbn13") String isbn13, @Param("memberId") Long memberId,
            Pageable pageable);

    // [6.6] BOOK-07 서비스 전체에서 리뷰 글이 있는 기록 수 (3개 미만이면 홈에서 숨김)
    long countByReviewIsNotNull();

    // [6.6] BOOK-07 방금 올라온 리뷰: 리뷰 글이 있는 기록 최신 N개 (N = Pageable 크기) + 쓴 회원
    @EntityGraph(attributePaths = "member")
    List<ReadingLog> findByReviewIsNotNullOrderByCreatedAtDescIdDesc(Pageable pageable);

    // [7.1] AI 추천: 내 기록 전부, 최근에 읽은 것부터 (페이지 없이. 프롬프트·읽은 책 빼기에 씀)
    List<ReadingLog> findAllByMemberIdOrderByCreatedAtDescIdDesc(Long memberId);
}
