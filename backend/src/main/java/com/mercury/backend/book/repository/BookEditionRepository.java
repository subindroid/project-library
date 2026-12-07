package com.mercury.backend.book.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mercury.backend.book.domain.BookEdition;

public interface BookEditionRepository extends JpaRepository<BookEdition, Long> {

    // [6.5] 이 책의 다른 판 (넣은 순서대로. 지금은 최대 1개)
    List<BookEdition> findByIsbn13OrderByIdAsc(String isbn13);

    // [12/7 QA BUG-14] 이 (책, 다른 판) 줄이 이미 있는지 (UQ에 걸리기 전에 확인)
    boolean existsByIsbn13AndEditionIsbn13(String isbn13, String editionIsbn13);
}
