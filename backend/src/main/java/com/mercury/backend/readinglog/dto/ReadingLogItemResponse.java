package com.mercury.backend.readinglog.dto;

import java.time.OffsetDateTime;

import com.mercury.backend.book.domain.Book;
import com.mercury.backend.global.config.TimeConfig;
import com.mercury.backend.readinglog.domain.ReadingLog;

/*
 * [6.6] API-LOG-01 내 서재 한 줄 (SB 매핑 S13: 표지·제목·저자·출판사·내 별점·내 리뷰)
 * id = reading_log 번호 → 화면이 LOG-03(고치기)·LOG-04(빼기)에 그대로 써요
 * createdAt의 날짜 = 읽은 날짜
 * book이 null인 경우는 없어야 하지만(reading_log.isbn13은 FK) 혹시 몰라 제목 등을 null로 둬요
 */
public record ReadingLogItemResponse(
        Long id,
        String isbn13,
        String title,
        String author,
        String publisher,
        String coverUrl,
        int rating,
        String review,
        OffsetDateTime createdAt) {

    public static ReadingLogItemResponse of(ReadingLog log, Book book) {
        return new ReadingLogItemResponse(
                log.getId(),
                log.getIsbn13(),
                book == null ? null : book.getTitle(),
                book == null ? null : book.getAuthor(),
                book == null ? null : book.getPublisher(),
                book == null ? null : book.getCoverUrl(),
                log.getRating(),
                log.getReview(),
                log.getCreatedAt().atZone(TimeConfig.SEOUL).toOffsetDateTime());
    }
}
