package com.mercury.backend.book.service;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.book.domain.Book;
import com.mercury.backend.book.domain.BookEdition;
import com.mercury.backend.book.repository.BookEditionRepository;
import com.mercury.backend.book.repository.BookRepository;
import com.mercury.backend.external.d4l.D4lBookDetail;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.sync.rule.D4lBookRules;

import lombok.RequiredArgsConstructor;

/*
 * [6.5] 책 상세가 book·book_edition에 쓰는 일 (메서드마다 짧은 트랜잭션)
 * 외부 API(카카오·정보나루)는 BookDetailService가 트랜잭션 밖에서 다 불러 놓고 결과만 여기로 넘겨요
 * → DB 연결을 외부 API 기다리는 동안 붙잡고 있지 않게 (6.4 PopularitySyncService와 같은 생각)
 * 왜 클래스를 따로? 같은 클래스 안에서 부르면 @Transactional이 안 먹어요(스프링 프록시를 안 거쳐서)
 */
@Service
@RequiredArgsConstructor
@Transactional
public class BookWriter {

    private final BookRepository bookRepository;
    private final BookEditionRepository bookEditionRepository;

    /* 처음 보는 책 넣기. 그사이 누가 먼저 넣었으면 그 줄을 돌려줌 */
    public Book insertIfAbsent(Book book) {
        return bookRepository.findById(book.getIsbn13()).orElseGet(() -> bookRepository.save(book));
    }

    /* 정보나루 상세 반영 (규칙 B5). detail이 비었으면 = 정보나루에 없는 책 → 시각만 (B6) */
    public Book applyD4l(String isbn13, Optional<D4lBookDetail> detail, LocalDateTime now) {
        Book book = find(isbn13);
        if (detail.isEmpty()) {
            book.markD4lChecked(now);
        } else {
            D4lBookDetail d = detail.get();
            book.applyD4lDetail(D4lBookRules.toYear(d.publicationYear()), D4lBookRules.blankToNull(d.classNo()),
                    D4lBookRules.cleanClassName(d.className()), d.description(), now);
        }
        return book;          // 트랜잭션 끝에 UPDATE (변경 감지)
    }

    /* 다른 판 저장 (규칙 B9). 못 찾았어도 "찾아봤음"은 남겨서 다시 안 찾음 */
    public Book saveEdition(String isbn13, Optional<String> editionIsbn13, LocalDateTime now) {
        Book book = find(isbn13);
        if (book.getEditionsFetchedAt() != null) {
            return book;      // 그사이 다른 요청이 먼저 찾음 (UQ에 안 걸리게)
        }
        // [12/7 QA BUG-14] 같은 (책, 다른 판) 줄이 이미 있으면 다시 넣지 않음
        // 줄은 있는데 editions_fetched_at만 비어 있던 책(데미안 9791164453115)이 열 때마다
        // UQ(uq_book_edition_isbn_edition)에 걸려 500이 났음 → 이제는 시각만 채우고 넘어감
        editionIsbn13
                .filter(e -> !bookEditionRepository.existsByIsbn13AndEditionIsbn13(isbn13, e))
                .ifPresent(e -> bookEditionRepository.save(BookEdition.of(isbn13, e, now)));
        book.markEditionsFetched(now);
        return book;
    }

    private Book find(String isbn13) {
        return bookRepository.findById(isbn13).orElseThrow(() -> new BusinessException(ErrorCode.BOOK_NOT_FOUND));
    }
}
