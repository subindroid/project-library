package com.mercury.backend.notification.repository;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mercury.backend.notification.domain.Notice;

public interface NoticeRepository extends JpaRepository<Notice, Long> {

    // [8.3] COMMON-05 누구나: 보이는 공지만, 최신순 (같은 시각이면 번호 큰 것 먼저). 홈 공지 1개 = 이 목록의 첫 줄
    Page<Notice> findByVisibleTrueOrderByCreatedAtDescIdDesc(Pageable pageable);

    // [8.3] COMMON-05 상세: 숨긴 공지는 없는 것처럼
    Optional<Notice> findByIdAndVisibleTrue(Long id);

    // [8.3] ADM-15 관리자 목록: 숨긴 것도, 제목·본문 검색 (keyword가 null이면 전부)
    @Query("""
            select n from Notice n
            where (:keyword is null or n.title like concat('%', :keyword, '%') or n.content like concat('%', :keyword, '%'))
            order by n.createdAt desc, n.id desc
            """)
    Page<Notice> adminSearch(@Param("keyword") String keyword, Pageable pageable);
}
