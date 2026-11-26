package com.mercury.backend.ai.dto;

import java.time.OffsetDateTime;
import java.util.List;

import com.mercury.backend.book.domain.Book;

/*
 * [7.1] API-AI-02 응답 data (API 목록 v2)
 * books = 화면에 보일 책 (최대 5권). filledBy: AI = AI가 고르고 카카오로 확인한 책, POPULAR = 인기 대출에서 채운 책
 * generatedAt = 만든 시각 (+09:00)
 */
public record AiRecommendResponse(List<Item> books, OffsetDateTime generatedAt) {

    public enum FilledBy {
        AI, POPULAR
    }

    public record Item(String isbn13, String title, String author, String publisher, String coverUrl,
            String reason, FilledBy filledBy) {

        public static Item of(Book book, String reason, FilledBy filledBy) {
            return new Item(book.getIsbn13(), book.getTitle(), book.getAuthor(), book.getPublisher(),
                    book.getCoverUrl(), reason, filledBy);
        }
    }
}
