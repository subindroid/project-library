package com.mercury.backend.book.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mercury.backend.book.domain.BookEdition;

public interface BookEditionRepository extends JpaRepository<BookEdition, Long> {

    // [6.5] 이 책의 다른 판 (넣은 순서대로. 지금은 최대 1개)
    List<BookEdition> findByIsbn13OrderByIdAsc(String isbn13);
}
