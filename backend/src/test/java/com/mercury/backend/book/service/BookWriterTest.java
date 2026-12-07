package com.mercury.backend.book.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.mercury.backend.book.domain.Book;
import com.mercury.backend.book.domain.BookEdition;
import com.mercury.backend.book.repository.BookEditionRepository;
import com.mercury.backend.book.repository.BookRepository;

/* [12/7 QA BUG-14] 다른 판 저장(saveEdition). 가짜는 인터페이스(저장소)에만 */
class BookWriterTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 7, 16, 0);
    private static final String ISBN = "9791164453115";      // 데미안(초판본) 더스토리
    private static final String EDITION = "9788937460449";   // 다른 판

    private final BookRepository bookRepository = mock(BookRepository.class);
    private final BookEditionRepository editionRepository = mock(BookEditionRepository.class);
    private final BookWriter writer = new BookWriter(bookRepository, editionRepository);

    private Book book() {
        Book b = Book.fromKakao(ISBN, "데미안", "헤르만 헤세", "더스토리", null, null, null, null, null, NOW);
        when(bookRepository.findById(ISBN)).thenReturn(Optional.of(b));
        return b;
    }

    @Test
    void 처음_찾은_다른_판은_저장하고_시각을_채운다() {
        Book b = book();
        when(editionRepository.existsByIsbn13AndEditionIsbn13(ISBN, EDITION)).thenReturn(false);

        writer.saveEdition(ISBN, Optional.of(EDITION), NOW);

        verify(editionRepository).save(any(BookEdition.class));
        assertThat(b.getEditionsFetchedAt()).isEqualTo(NOW);
    }

    @Test
    void 줄이_이미_있으면_다시_넣지_않고_시각만_채운다() {
        // BUG-14: book_edition 줄은 있는데 editions_fetched_at이 비어 있던 경우 → 예전엔 UQ 위반 500
        Book b = book();
        when(editionRepository.existsByIsbn13AndEditionIsbn13(ISBN, EDITION)).thenReturn(true);

        writer.saveEdition(ISBN, Optional.of(EDITION), NOW);

        verify(editionRepository, never()).save(any(BookEdition.class));
        assertThat(b.getEditionsFetchedAt()).isEqualTo(NOW);
    }

    @Test
    void 다른_판이_없으면_시각만_채운다() {
        Book b = book();

        writer.saveEdition(ISBN, Optional.empty(), NOW);

        verify(editionRepository, never()).save(any(BookEdition.class));
        assertThat(b.getEditionsFetchedAt()).isEqualTo(NOW);
    }
}
