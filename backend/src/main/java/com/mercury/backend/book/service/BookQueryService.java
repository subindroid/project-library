package com.mercury.backend.book.service;

import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.book.domain.Book;
import com.mercury.backend.book.repository.BookRepository;

import lombok.RequiredArgsConstructor;

/*
 * 책 찾기 (다른 패키지가 book 표를 볼 때 여기로, 패키지 개편안 규칙). 책 상세 API는 6.5에서
 * [6.6] findByIsbns: 내 서재·방금 올라온 리뷰가 제목·표지를 붙일 때
 */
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

    /*
     * [6.6] ISBN 여러 개 → { ISBN: 책 } (한 번의 쿼리로)
     * 목록 줄마다 findById를 부르면 쿼리가 줄 수만큼 나가요(N+1). 그래서 한 번에 읽고 Map으로 찾아 써요
     */
    public Map<String, Book> findByIsbns(Collection<String> isbns) {
        return bookRepository.findAllById(isbns).stream()
                .collect(Collectors.toMap(Book::getIsbn13, Function.identity()));
    }
}
