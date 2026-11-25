package com.mercury.backend.readinglog.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

import com.mercury.backend.book.domain.Book;
import com.mercury.backend.book.repository.BookRepository;
import com.mercury.backend.book.service.BookDetailService;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.readinglog.domain.ForbiddenWord;
import com.mercury.backend.readinglog.domain.ReadingLog;
import com.mercury.backend.readinglog.dto.MyReadingLogResponse;
import com.mercury.backend.readinglog.dto.ReadingLogCreateRequest;
import com.mercury.backend.readinglog.dto.ReadingLogUpdateRequest;
import com.mercury.backend.readinglog.repository.ForbiddenWordRepository;
import com.mercury.backend.readinglog.repository.ReadingLogRepository;

import jakarta.persistence.EntityManager;

/*
 * [6.6] LOG-02·03·04 흐름. 가짜(Mockito)는 인터페이스에만 써요 (수빈 PC Mockito 설정, 11/13)
 * - ReadingLogWriter·ForbiddenWordChecker는 진짜 객체 + 가짜 저장소
 * - BookDetailService도 진짜 객체. findOrFetch는 book 표에 책이 있으면 bookRepository만 써서,
 *   나머지 부품(카카오·정보나루 등)은 null로 둬도 돼요
 */
class ReadingLogServiceTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 25, 20, 0);
    private static final String ISBN = "9788936434120";
    private static final Long ME = 7L;

    private final ReadingLogRepository readingLogRepository = mock(ReadingLogRepository.class);
    private final ForbiddenWordRepository forbiddenWordRepository = mock(ForbiddenWordRepository.class);
    private final BookRepository bookRepository = mock(BookRepository.class);
    private final EntityManager entityManager = mock(EntityManager.class);
    private final Clock clock = Clock.fixed(ZonedDateTime.of(NOW, SEOUL).toInstant(), SEOUL);

    private final ReadingLogService service = new ReadingLogService(
            readingLogRepository,
            new ReadingLogWriter(readingLogRepository, entityManager),
            new ForbiddenWordChecker(forbiddenWordRepository),
            new BookDetailService(bookRepository, null, null, null, null, null, clock),
            clock);

    ReadingLogServiceTest() {
        when(forbiddenWordRepository.findAll()).thenReturn(List.of(word("바보")));
        when(bookRepository.findById(ISBN)).thenReturn(Optional.of(
                Book.fromD4l(ISBN, "소년이 온다", "한강", "창비", 2014, "813.7", null, NOW)));
        // 저장하면 번호 77을 붙여서 돌려준다고 치기 (진짜 DB는 AUTO_INCREMENT)
        when(readingLogRepository.saveAndFlush(any())).thenAnswer(inv -> {
            ReadingLog log = inv.getArgument(0);
            ReflectionTestUtils.setField(log, "id", 77L);
            return log;
        });
    }

    @Test
    void 비로그인이면_401() {
        assertThatThrownBy(() -> service.create(null, new ReadingLogCreateRequest(ISBN, 5, null)))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.LOGIN_REQUIRED));
    }

    @Test
    void ISBN_모양이_틀리면_400() {
        assertThatThrownBy(() -> service.create(ME, new ReadingLogCreateRequest("12345", 5, null)))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_INPUT));
    }

    @Test
    void 리뷰에_금칙어가_있으면_400_FORBIDDEN_WORD() {
        assertThatThrownBy(() -> service.create(ME, new ReadingLogCreateRequest(ISBN, 5, "바 보 같은 책")))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN_WORD));
    }

    @Test
    void 이미_있는_책이면_409이고_책을_찾지도_않는다() {
        when(readingLogRepository.existsByMemberIdAndIsbn13(ME, ISBN)).thenReturn(true);

        assertThatThrownBy(() -> service.create(ME, new ReadingLogCreateRequest(ISBN, 5, null)))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.READING_LOG_DUPLICATED));
        verify(bookRepository, never()).findById(anyString());     // 카카오까지 갈 일도 없음
    }

    @Test
    void 저장하면_내_기록_모양으로_돌려준다() {
        MyReadingLogResponse res = service.create(ME, new ReadingLogCreateRequest(" " + ISBN + " ", 5, "  좋았어요  "));

        assertThat(res.id()).isEqualTo(77L);
        assertThat(res.rating()).isEqualTo(5);
        assertThat(res.review()).isEqualTo("좋았어요");                    // 앞뒤 공백 정리
        assertThat(res.createdAt().toString()).isEqualTo("2026-11-25T20:00+09:00");
    }

    @Test
    void 빈_리뷰는_null로_저장() {
        MyReadingLogResponse res = service.create(ME, new ReadingLogCreateRequest(ISBN, 3, "   "));
        assertThat(res.review()).isNull();
    }

    @Test
    void 동시에_두_번_눌러_UQ에_걸리면_409() {
        // doThrow(...).when(...): 위 생성자에서 이미 정한 동작을 덮어쓸 때는 이 모양 (when(...)으로 쓰면 이전 동작이 한 번 실행돼요)
        doThrow(new DataIntegrityViolationException("uq")).when(readingLogRepository).saveAndFlush(any());

        assertThatThrownBy(() -> service.create(ME, new ReadingLogCreateRequest(ISBN, 5, null)))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.READING_LOG_DUPLICATED));
    }

    @Test
    void 고치기_별점만_보내면_리뷰는_그대로() {
        ReadingLog log = savedLog(5, "처음 리뷰");
        when(readingLogRepository.findByIdAndMemberId(77L, ME)).thenReturn(Optional.of(log));
        ReadingLogUpdateRequest req = new ReadingLogUpdateRequest();
        req.setRating(3);

        MyReadingLogResponse res = service.update(ME, 77L, req);

        assertThat(res.rating()).isEqualTo(3);
        assertThat(res.review()).isEqualTo("처음 리뷰");
    }

    @Test
    void 고치기_review_null이면_리뷰_글만_지운다() {
        ReadingLog log = savedLog(5, "처음 리뷰");
        when(readingLogRepository.findByIdAndMemberId(77L, ME)).thenReturn(Optional.of(log));
        ReadingLogUpdateRequest req = new ReadingLogUpdateRequest();
        req.setReview(null);

        MyReadingLogResponse res = service.update(ME, 77L, req);

        assertThat(res.rating()).isEqualTo(5);              // 별점은 그대로
        assertThat(res.review()).isNull();
        assertThat(log.getUpdatedAt()).isEqualTo(NOW);
        assertThat(log.getCreatedAt()).isEqualTo(NOW.minusDays(3));   // 읽은 날짜는 안 바뀜
    }

    @Test
    void 남의_기록을_고치거나_빼면_404() {
        when(readingLogRepository.findByIdAndMemberId(77L, ME)).thenReturn(Optional.empty());
        ReadingLogUpdateRequest req = new ReadingLogUpdateRequest();
        req.setRating(1);

        assertThatThrownBy(() -> service.update(ME, 77L, req))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND));
        assertThatThrownBy(() -> service.delete(ME, 77L))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND));
    }

    @Test
    void 내_기록은_뺄_수_있다() {
        ReadingLog log = savedLog(4, null);
        when(readingLogRepository.findByIdAndMemberId(77L, ME)).thenReturn(Optional.of(log));

        service.delete(ME, 77L);

        verify(readingLogRepository).delete(log);
    }

    /* 3일 전에 저장해 둔 기록 */
    private static ReadingLog savedLog(int rating, String review) {
        ReadingLog log = ReadingLog.create(null, ISBN, rating, review, NOW.minusDays(3));
        ReflectionTestUtils.setField(log, "id", 77L);
        return log;
    }

    /* ForbiddenWord는 만드는 메서드가 없어서(관리자 화면 ADM-06 때 생김) 테스트에서만 칸을 직접 채움 */
    private static ForbiddenWord word(String w) {
        ForbiddenWord fw = BeanUtils.instantiateClass(ForbiddenWord.class);
        ReflectionTestUtils.setField(fw, "word", w);
        return fw;
    }
}
