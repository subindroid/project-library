package com.mercury.backend.book.repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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
         * 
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

        /* [6.5] BOOK-01: 이 목록의 가장 최근 기준일 (없으면 빈 값) */
        @Query("""
                        select max(p.baseDate) from BookPopularity p
                        where p.listType = :listType and p.ageGroup = :ageGroup and p.gender = :gender
                        """)
        Optional<LocalDate> findLatestBaseDate(@Param("listType") ListType listType,
                        @Param("ageGroup") AgeGroup ageGroup, @Param("gender") Gender gender);

        /* [6.5] BOOK-01: 한 묶음을 응답 순서(seq)대로, 페이지로 */
        Page<BookPopularity> findByListTypeAndBaseDateAndAgeGroupAndGenderOrderBySeqAsc(ListType listType,
                        LocalDate baseDate, AgeGroup ageGroup, Gender gender, Pageable pageable);

        /* [6.5] BOOK-01 size=0: 몇 권인지만 */
        long countByListTypeAndBaseDateAndAgeGroupAndGender(ListType listType, LocalDate baseDate, AgeGroup ageGroup,
                        Gender gender);

        /* [6.6] 오늘의 책 후보: 한 묶음의 앞 100권 (Top100 = 이름에 숫자를 쓰면 그 개수만 읽음) */
        List<BookPopularity> findTop100ByListTypeAndBaseDateAndAgeGroupAndGenderOrderBySeqAsc(ListType listType,
                        LocalDate baseDate, AgeGroup ageGroup, Gender gender);

        // [7.5] NOTI-02: 이 목록을 마지막으로 수집한 시각 (없으면 빈 값) → "이번 달 인기 도서가 새로 들어왔나"
        @Query("select max(p.collectedAt) from BookPopularity p where p.listType = :listType")
        Optional<LocalDateTime> findLatestCollectedAt(@Param("listType") ListType listType);
}
