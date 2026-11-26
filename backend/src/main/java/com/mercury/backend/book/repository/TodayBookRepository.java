package com.mercury.backend.book.repository;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mercury.backend.book.domain.TodayBook;

/* [6.6] 오늘의 책. 기본 키 타입이 날짜라서 JpaRepository<TodayBook, LocalDate> */
public interface TodayBookRepository extends JpaRepository<TodayBook, LocalDate> {

    // from 날짜부터 뽑힌 책들 (최근 7일 안에 나온 책은 다시 안 뽑기, ERD 4-24 [v6])
    @Query("select t.isbn13 from TodayBook t where t.pickDate >= :from")
    List<String> findIsbnsSince(@Param("from") LocalDate from);
}
