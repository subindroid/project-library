package com.mercury.backend.book.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import com.mercury.backend.book.domain.Book;
import com.mercury.backend.book.domain.BookEdition;
import com.mercury.backend.book.dto.BookDetailResponse;
import com.mercury.backend.book.repository.BookEditionRepository;
import com.mercury.backend.book.repository.BookRepository;
import com.mercury.backend.external.d4l.D4lBookDetail;
import com.mercury.backend.external.d4l.D4lClient;
import com.mercury.backend.external.kakao.KakaoBookClient;
import com.mercury.backend.external.kakao.KakaoBookDoc;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.readinglog.dto.BookReviewSummary;
import com.mercury.backend.readinglog.service.ReadingLogQueryService;
import com.mercury.backend.sync.rule.D4lBookRules;
import com.mercury.backend.usage.service.ApiLimitReachedException;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/*
 * [6.5] API-BOOK-03 책 상세 (규칙 B1~B9)
 *
 * 흐름
 *   1) book 표에 없으면 카카오에서 ISBN으로 찾아 저장 (카카오도 모르면 404 BOOK_NOT_FOUND)
 *   2) 정보나루 상세를 아직 안 받았으면(d4l_fetched_at IS NULL) srchDtlList로 보강
 *      → KDC 이름(class_name)도 여기서 채워짐. 실패하거나 몫을 다 쓰면 그냥 넘어감(카카오 값으로 보여 주고 다음에 다시)
 *   3) 다른 판을 아직 안 찾았으면(editions_fetched_at IS NULL) 카카오 제목 검색으로 1개 찾기. 실패하면 다음에 다시
 *   4) 별점·리뷰는 readinglog 패키지에 물어봄
 *
 * 이 클래스에는 @Transactional이 없어요. 외부 API를 부르는 동안 DB 연결을 붙잡지 않게,
 * 쓰기는 BookWriter(짧은 트랜잭션)에 맡겨요
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BookDetailService {

    static final int EDITION_SEARCH_SIZE = 20;      // 카카오 제목 검색에서 볼 책 수 [제안]

    private final BookRepository bookRepository;
    private final BookEditionRepository bookEditionRepository;
    private final BookWriter bookWriter;
    private final KakaoBookClient kakaoBookClient;
    private final D4lClient d4lClient;
    private final ReadingLogQueryService readingLogQueryService;
    private final Clock clock;

    /* API-BOOK-03. memberId = 로그인한 회원 번호(비로그인 null) */
    public BookDetailResponse getBook(String isbn13, Long memberId) {
        Book book = findOrFetch(isbn13);
        if (book.getD4lFetchedAt() == null) {
            book = enrichFromD4l(book);
        }
        if (book.getEditionsFetchedAt() == null) {
            book = findEdition(book);
        }
        BookReviewSummary reviews = readingLogQueryService.summarize(isbn13, memberId);
        return BookDetailResponse.of(book, reviews);
    }

    /*
     * 소장 조회(BOOK-05)가 쓸 판 목록: 대표 ISBN + 다른 판 최대 1개
     * 다른 판을 아직 안 찾았으면 이때 찾아요 (규칙 B9 "먼저 오는 때 한 번")
     */
    public List<String> editionIsbns(String isbn13) {
        Book book = findOrFetch(isbn13);
        if (book.getEditionsFetchedAt() == null) {
            findEdition(book);
        }
        List<String> isbns = new ArrayList<>();
        isbns.add(isbn13);
        bookEditionRepository.findByIsbn13OrderByIdAsc(isbn13).stream()
                .map(BookEdition::getEditionIsbn13)
                .filter(e -> !e.equals(isbn13))
                .findFirst()                                  // 판 최대 2개
                .ifPresent(isbns::add);
        return isbns;
    }

    /*
     * 1) book 표에서, 없으면 카카오에서
     * [6.6] public으로 바꿈: 읽었어요(LOG-02)가 "book에 없는 ISBN이면 먼저 카카오에서 받아 저장"에 그대로 써요
     */
    public Book findOrFetch(String isbn13) {
        if (!D4lBookRules.validIsbn13(isbn13)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", "isbn13"));
        }
        Optional<Book> saved = bookRepository.findById(isbn13);
        if (saved.isPresent()) {
            return saved.get();
        }
        KakaoBookDoc k = kakaoBookClient.findByIsbn(isbn13)                 // 카카오 실패 = 502 EXTERNAL_API_ERROR
                .orElseThrow(() -> new BusinessException(ErrorCode.BOOK_NOT_FOUND));
        return saveKakao(isbn13, k);
    }

    /*
     * [7.1] 카카오 검색에서 이미 받은 책을 그대로 저장 (AI 추천: 카카오 확인을 통과한 책, AI-05 ⑩)
     * 카카오를 다시 부르지 않아요. 이미 book에 있으면 그 줄을 돌려줌
     */
    public Book saveFromKakao(KakaoBookDoc k) {
        String isbn13 = k.isbn13();
        if (!D4lBookRules.validIsbn13(isbn13)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", "isbn13"));
        }
        return bookRepository.findById(isbn13).orElseGet(() -> saveKakao(isbn13, k));
    }

    /* 카카오 결과 → book 한 줄 (findOrFetch·saveFromKakao가 같이 씀) */
    private Book saveKakao(String isbn13, KakaoBookDoc k) {
        String author = k.authors() == null || k.authors().isEmpty() ? null : String.join(", ", k.authors());  // B2
        Book book = Book.fromKakao(isbn13, k.title(), author, blank(k.publisher()), blank(k.thumbnail()),
                blank(k.contents()), null, null, null, LocalDateTime.now(clock));   // 출판연도·KDC는 정보나루에서 (B3)
        try {
            return bookWriter.insertIfAbsent(book);
        } catch (DataIntegrityViolationException e) {
            // 같은 책을 두 사람이 동시에 처음 열면 한쪽 INSERT가 기본 키에 걸려요 → 먼저 들어간 줄을 씀
            return bookRepository.findById(isbn13).orElseThrow(() -> e);
        }
    }

    /* 2) 정보나루 상세 보강. 실패해도 책 상세는 보여 줘야 해서 예외를 밖으로 안 던져요 */
    private Book enrichFromD4l(Book book) {
        Optional<D4lBookDetail> detail;
        try {
            detail = d4lClient.bookDetail(book.getIsbn13());
        } catch (ApiLimitReachedException e) {
            log.info("정보나루 상세 몫을 다 써서 카카오 정보로만 보여 줌 ({})", book.getIsbn13());
            return book;
        } catch (BusinessException | IllegalStateException e) {
            log.warn("정보나루 상세 실패, 다음에 다시 ({}): {}", book.getIsbn13(), e.getMessage());
            return book;
        }
        return bookWriter.applyD4l(book.getIsbn13(), detail, LocalDateTime.now(clock));
    }

    /* 3) 다른 판 찾기. 실패하면 editions_fetched_at을 안 채워서 다음에 다시 */
    private Book findEdition(Book book) {
        List<KakaoBookDoc> results;
        try {
            String query = EditionPicker.normalizeTitleForSearch(book.getTitle());
            results = query.isEmpty() ? List.of() : kakaoBookClient.searchByTitle(query, EDITION_SEARCH_SIZE);
        } catch (BusinessException | IllegalStateException e) {
            log.warn("다른 판 찾기 실패, 다음에 다시 ({}): {}", book.getIsbn13(), e.getMessage());
            return book;
        }
        Optional<String> edition = EditionPicker.pick(book.getIsbn13(), book.getTitle(), book.getAuthor(), results);
        return bookWriter.saveEdition(book.getIsbn13(), edition, LocalDateTime.now(clock));
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s;
    }
}
