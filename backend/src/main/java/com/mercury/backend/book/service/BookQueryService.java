package com.mercury.backend.book.service;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.book.domain.Book;
import com.mercury.backend.book.repository.BookRepository;

import lombok.RequiredArgsConstructor;

/* 책 찾기 (다른 패키지가 book 표를 볼 때 여기로, 패키지 개편안 규칙). 책 상세 API는 6.5에서 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BookQueryService {

    private final BookRepository bookRepository;

    /* 이 ISBN들 중 book 표에 아직 없는 것 (한 번의 쿼리로) */
    public Set<String> findMissing(Collection<String> isbns) {
        Set<String> missing = new HashSet<>(isbns);
        bookRepository.findAllById(isbns).stream().map(Book::getIsbn13).forEach(missing::remove);
        return missing;
    }
}