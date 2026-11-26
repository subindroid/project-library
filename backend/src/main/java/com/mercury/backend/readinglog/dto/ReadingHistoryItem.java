package com.mercury.backend.readinglog.dto;

import com.mercury.backend.book.domain.Book;
import com.mercury.backend.readinglog.domain.ReadingLog;

/*
 * [7.1] AI 추천에 넣는 독서 기록 한 줄 (AI-04 ⑨ B안: 별점·리뷰 포함)
 * title·author는 book 표 값. 책 줄은 FK라서 늘 있지만, 혹시 없으면 null (부르는 쪽이 건너뜀)
 */
public record ReadingHistoryItem(String isbn13, String title, String author, int rating, String review) {

    public static ReadingHistoryItem of(ReadingLog log, Book book) {
        return new ReadingHistoryItem(log.getIsbn13(), book == null ? null : book.getTitle(),
                book == null ? null : book.getAuthor(), log.getRating(), log.getReview());
    }
}
