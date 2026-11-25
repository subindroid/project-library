package com.mercury.backend.book.dto;

import java.util.List;

import com.mercury.backend.book.domain.Book;
import com.mercury.backend.book.domain.BookSource;
import com.mercury.backend.readinglog.dto.BookReviewSummary;
import com.mercury.backend.readinglog.dto.MyReadingLogResponse;
import com.mercury.backend.readinglog.dto.ReviewResponse;

/*
 * [6.5] API-BOOK-03 책 상세 응답 data (API 목록 v2 2-5)
 * kdc = book.class_no, kdcName = book.class_name (없으면 둘 다 null → 화면이 주제 칩을 숨김, [11/23])
 */
public record BookDetailResponse(
        String isbn13,
        String title,
        String author,
        String publisher,
        Integer pubYear,
        String coverUrl,
        String description,
        BookSource descriptionSource,
        String kdc,
        String kdcName,
        Double ratingAverage,
        long reviewCount,
        MyReadingLogResponse myReadingLog,
        List<ReviewResponse> latestReviews) {

    public static BookDetailResponse of(Book b, BookReviewSummary r) {
        return new BookDetailResponse(b.getIsbn13(), b.getTitle(), b.getAuthor(), b.getPublisher(), b.getPubYear(),
                b.getCoverUrl(), b.getDescription(), b.getDescriptionSource(), b.getClassNo(), b.getClassName(),
                r.ratingAverage(), r.reviewCount(), r.myReadingLog(), r.latestReviews());
    }
}
