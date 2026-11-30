package com.mercury.backend.ai.dto;

import java.util.List;

import com.mercury.backend.book.domain.Book;

/*
 * [7.3] API-AI-04 응답 data (API 목록 v2 2-7)
 * matches = 잘 맞는 책 최대 3, similar = 비슷한 책 최대 2. 둘 다 비면 화면이 "찾지 못했어요" (AI-07 ⑤)
 */
public record AiBookSearchResponse(String mode, List<Item> matches, List<Item> similar) {

    public record Item(String isbn13, String title, String author, String coverUrl, String reason) {

        public static Item of(Book book, String reason) {
            return new Item(book.getIsbn13(), book.getTitle(), book.getAuthor(), book.getCoverUrl(), reason);
        }
    }
}
