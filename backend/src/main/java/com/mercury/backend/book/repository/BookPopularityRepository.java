package com.mercury.backend.book.repository;

import java.time.LocalDate;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mercury.backend.book.domain.BookPopularity;
import com.mercury.backend.book.domain.ListType;
import com.mercury.backend.member.domain.AgeGroup;
import com.mercury.backend.member.domain.Gender;

public interface BookPopularityRepository extends JpaRepository<BookPopularity, Long> {

    /*
     * 한 묶음 지우기 (덮어쓰기 전에, 규칙 P9). 지운 줄 수를 돌려줌
     * @Query delete는 바로 DB에 나가요 → 뒤에서 같은 묶음을 넣어도 UQ에 안 걸림
     * (그냥 deleteAll은 넣기보다 늦게 나갈 수 있어요. 5.2b 운영시간 때 겪은 문제)
     */
    @Modifying
    @Query("""
            delete from BookPopularity p
            where p.listType = :listType and p.baseDate = :baseDate
              and p.ageGroup = :ageGroup and p.gender = :gender
            """)
    int deleteSnapshot(@Param("listType") ListType listType, @Param("baseDate") LocalDate baseDate,
            @Param("ageGroup") AgeGroup ageGroup, @Param("gender") Gender gender);

    /* 기준일이 before보다 앞선 줄 지우기 (최근 3개월만 남김, 규칙 P10·7장) */
    @Modifying
    @Query("delete from BookPopularity p where p.baseDate < :before")
    int deleteOlderThan(@Param("before") LocalDate before);
}