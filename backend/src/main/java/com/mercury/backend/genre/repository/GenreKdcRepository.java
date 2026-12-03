package com.mercury.backend.genre.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mercury.backend.genre.domain.GenreKdc;

public interface GenreKdcRepository extends JpaRepository<GenreKdc, Integer> {

    // [8.3] ADM-14 목록: 전부 (장르로 묶는 건 서비스가). 장르 12개 × 몇 줄이라 한 번에 읽어요
    List<GenreKdc> findAllByOrderByGenreIdAscKdcPrefixAsc();

    // [8.3] ADM-14 한 장르의 앞자리
    List<GenreKdc> findByGenreIdOrderByKdcPrefixAsc(Integer genreId);

    /*
     * [8.3] ADM-14 통째로 바꾸기 1/2: 이 장르 줄 전부 지우기 (바로 DELETE 쿼리를 보냄)
     * 왜 deleteAll(목록)이 아니라 쿼리로? JPA는 모아 둔 일을 "INSERT 먼저, DELETE 나중" 순서로 보내서
     *   "813 지우고 813 다시 넣기"가 UQ에 걸려요. 쿼리로 지우면 그 자리에서 DELETE가 먼저 나가요
     */
    @Modifying
    @Query("delete from GenreKdc k where k.genreId = :genreId")
    int deleteByGenreId(@Param("genreId") Integer genreId);
}
