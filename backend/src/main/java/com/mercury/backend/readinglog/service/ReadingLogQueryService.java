package com.mercury.backend.readinglog.service;

import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.book.domain.Book;
import com.mercury.backend.book.service.BookQueryService;
import com.mercury.backend.global.common.PageResponse;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.member.dto.MeResponse;
import com.mercury.backend.readinglog.domain.ReadingLog;
import com.mercury.backend.readinglog.domain.ReviewSort;
import com.mercury.backend.readinglog.dto.BookReviewSummary;
import com.mercury.backend.readinglog.dto.MyReadingLogResponse;
import com.mercury.backend.readinglog.dto.ReadingHistoryItem;
import com.mercury.backend.readinglog.dto.ReadingLogItemResponse;
import com.mercury.backend.readinglog.dto.RecentReviewResponse;
import com.mercury.backend.readinglog.dto.ReviewResponse;
import com.mercury.backend.readinglog.repository.ReadingLogRepository;
import com.mercury.backend.sync.rule.D4lBookRules;

import lombok.RequiredArgsConstructor;

/*
 * [6.5] 별점·리뷰 읽기 (다른 패키지가 reading_log를 볼 때 여기로, 패키지 개편안 규칙)
 * [6.6] 내 서재 목록(LOG-01)·내 서재 요약(/api/me)·리뷰 전체(BOOK-04)·방금 올라온 리뷰(BOOK-07) 더함
 * [7.1] AI 추천에 넣을 독서 기록(historyForAi) 더함
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReadingLogQueryService {

    static final int RECENT_DEFAULT_SIZE = 3;      // [6.6] BOOK-07 기본 3개
    static final int RECENT_MAX_SIZE = 10;         // [6.6][제안] 홈 칸이라 많이 줄 일이 없음
    static final int RECENT_MIN_TOTAL = 3;         // [6.6] 전체 리뷰가 3개 미만이면 [] (BOOK-05 ⑥)

    private final ReadingLogRepository readingLogRepository;
    private final BookQueryService bookQueryService;

    /* 책 상세(BOOK-03)용. memberId = 로그인한 회원 번호, 비로그인이면 null */
    public BookReviewSummary summarize(String isbn13, Long memberId) {
        Double rounded = ReadingLogRules.roundAverage(readingLogRepository.averageRating(isbn13));  // 4.5833 → 4.6
        long reviewCount = readingLogRepository.countByIsbn13AndReviewIsNotNull(isbn13);

        if (memberId == null) {
            return new BookReviewSummary(rounded, reviewCount, null, List.of());   // 비회원: 평균·수만
        }
        MyReadingLogResponse mine = readingLogRepository.findByMemberIdAndIsbn13(memberId, isbn13)
                .map(MyReadingLogResponse::from)
                .orElse(null);
        List<ReviewResponse> latest = readingLogRepository
                .findTop3ByIsbn13AndReviewIsNotNullOrderByCreatedAtDescIdDesc(isbn13).stream()
                .map(ReviewResponse::from)
                .toList();
        return new BookReviewSummary(rounded, reviewCount, mine, latest);
    }

    /*
     * [6.6] API-LOG-01 내 서재 목록 (최근에 읽은 것부터)
     * 1) 이 페이지의 기록만 읽고 → 2) 그 책들을 한 번에 읽어서(findByIsbns) → 3) 한 줄씩 합쳐요
     * size=0이면 몇 권인지만 (items는 [])
     */
    public PageResponse<ReadingLogItemResponse> getMyLogs(Long memberId, Integer page, Integer size) {
        ReadingLogService.requireLogin(memberId);
        int p = ReadingLogRules.checkPage(page);
        int s = ReadingLogRules.checkSize(size);
        if (s == 0) {
            return new PageResponse<>(List.of(), p, 0, readingLogRepository.countByMemberId(memberId));
        }
        Page<ReadingLog> logs = readingLogRepository.findByMemberIdOrderByCreatedAtDescIdDesc(memberId,
                PageRequest.of(p, s));
        Map<String, Book> books = bookQueryService.findByIsbns(logs.map(ReadingLog::getIsbn13).toList());
        return PageResponse.of(logs.map(log -> ReadingLogItemResponse.of(log, books.get(log.getIsbn13()))));
    }

    /*
     * [7.1] AI 추천(AI-02)에 넣을 내 독서 기록 전부: 최근에 읽은 것부터 { ISBN, 제목, 저자, 별점, 리뷰 }
     * 몇 권을 프롬프트에 넣을지는 ai 패키지가 정해요(앞에서 20권). "읽은 책 빼기"는 전부로 해요
     */
    public List<ReadingHistoryItem> historyForAi(Long memberId) {
        List<ReadingLog> logs = readingLogRepository.findAllByMemberIdOrderByCreatedAtDescIdDesc(memberId);
        Map<String, Book> books = bookQueryService.findByIsbns(logs.stream().map(ReadingLog::getIsbn13).toList());
        return logs.stream()
                .map(log -> ReadingHistoryItem.of(log, books.get(log.getIsbn13())))
                .toList();
    }

    /* [6.6] /api/me 의 내 서재 요약 { readingCount, ratingAverage } */
    public MeResponse.Library librarySummary(Long memberId) {
        long count = readingLogRepository.countByMemberId(memberId);
        Double average = ReadingLogRules.roundAverage(readingLogRepository.averageRatingByMember(memberId));
        return new MeResponse.Library(count, average);
    }

    /*
     * [6.6] API-BOOK-04 리뷰 전체 (회원만). 내 리뷰는 맨 위에 한 번, 리뷰 글이 있는 기록만
     * 정렬마다 저장소 메서드가 하나씩이라 switch로 골라요 (모든 경우를 다 적어야 컴파일돼요)
     */
    public PageResponse<ReviewResponse> getBookReviews(String isbn13, Long memberId, ReviewSort sort,
            Integer page, Integer size) {
        ReadingLogService.requireLogin(memberId);
        if (!D4lBookRules.validIsbn13(isbn13)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", "isbn13"));
        }
        int p = ReadingLogRules.checkPage(page);
        int s = ReadingLogRules.checkSize(size);
        if (s == 0) {
            return new PageResponse<>(List.of(), p, 0, readingLogRepository.countByIsbn13AndReviewIsNotNull(isbn13));
        }
        Pageable pageable = PageRequest.of(p, s);
        Page<ReadingLog> logs = switch (sort == null ? ReviewSort.LATEST : sort) {
            case LATEST -> readingLogRepository.findReviewsLatest(isbn13, memberId, pageable);
            case RATING_HIGH -> readingLogRepository.findReviewsRatingHigh(isbn13, memberId, pageable);
            case RATING_LOW -> readingLogRepository.findReviewsRatingLow(isbn13, memberId, pageable);
        };
        return PageResponse.of(logs.map(ReviewResponse::from));
    }

    /*
     * [6.6] API-BOOK-07 홈 '방금 올라온 리뷰' (누구나)
     * 비회원(memberId null)이면 글·쓴 사람을 null로 (RecentReviewResponse.of)
     * 서비스 전체 리뷰가 3개 미만이면 [] → 화면이 칸을 숨김
     */
    public List<RecentReviewResponse> getRecentReviews(Long memberId, Integer size) {
        int s = size == null ? RECENT_DEFAULT_SIZE : size;
        if (s < 1 || s > RECENT_MAX_SIZE) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", "size"));
        }
        if (readingLogRepository.countByReviewIsNotNull() < RECENT_MIN_TOTAL) {
            return List.of();
        }
        List<ReadingLog> logs = readingLogRepository.findByReviewIsNotNullOrderByCreatedAtDescIdDesc(
                PageRequest.of(0, s));
        Map<String, Book> books = bookQueryService.findByIsbns(logs.stream().map(ReadingLog::getIsbn13).toList());
        boolean loggedIn = memberId != null;
        return logs.stream()
                .map(log -> RecentReviewResponse.of(log, books.get(log.getIsbn13()), loggedIn))
                .toList();
    }
}
