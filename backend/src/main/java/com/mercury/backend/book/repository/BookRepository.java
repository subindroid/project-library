package com.mercury.backend.book.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mercury.backend.book.domain.Book;

public interface BookRepository extends JpaRepository<Book, String> {
    // findAllById(ISBN 목록) = 이미 있는 책 한 번에 찾기 (JpaRepository에 원래 있음)
}