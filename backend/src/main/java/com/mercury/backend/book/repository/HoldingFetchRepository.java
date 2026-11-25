package com.mercury.backend.book.repository;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mercury.backend.book.domain.HoldingFetch;
import com.mercury.backend.book.domain.HoldingSource;

public interface HoldingFetchRepository extends JpaRepository<HoldingFetch, Long> {

    // [6.5] 이 ISBN·출처의 저장된 결과 (오늘 것이면 캐시, 예전 것이면 실패했을 때 보여 줄 결과)
    Optional<HoldingFetch> findByIsbn13AndSource(String isbn13, HoldingSource source);

    /*
     * [6.5] 한 줄 지우기 (다시 넣기 전에). @Query delete는 바로 DB로 나가서 뒤의 INSERT가 UQ에 안 걸려요
     * holding_library 줄은 DB의 ON DELETE CASCADE가 같이 지워요
     */
    @Modifying
    @Query("delete from HoldingFetch f where f.isbn13 = :isbn13 and f.source = :source")
    int deleteOne(@Param("isbn13") String isbn13, @Param("source") HoldingSource source);

    // [6.5] 7일 지난 조회 지우기 (규칙 C9). 지운 줄 수
    @Modifying
    @Query("delete from HoldingFetch f where f.fetchedAt < :before")
    int deleteOlderThan(@Param("before") LocalDateTime before);
}
