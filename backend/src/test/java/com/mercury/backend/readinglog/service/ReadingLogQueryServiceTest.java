package com.mercury.backend.readinglog.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import com.mercury.backend.book.domain.Book;
import com.mercury.backend.book.repository.BookRepository;
import com.mercury.backend.book.service.BookQueryService;
import com.mercury.backend.global.common.PageResponse;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.member.dto.MeResponse;
import com.mercury.backend.readinglog.domain.ReadingLog;
import com.mercury.backend.readinglog.dto.ReadingLogItemResponse;
import com.mercury.backend.readinglog.repository.ReadingLogRepository;

/* [6.6] LOG-01 내 서재 목록 + /api/me 요약. 가짜는 인터페이스(저장소)에만 */
class ReadingLogQueryServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 25, 20, 0);
    private static final Long ME = 7L;

    private final ReadingLogRepository readingLogRepository = mock(ReadingLogRepository.class);
    private final BookRepository bookRepository = mock(BookRepository.class);
    private final ReadingLogQueryService service =
            new ReadingLogQueryService(readingLogRepository, new BookQueryService(bookRepository));

    @Test
    void 비로그인이면_401() {
        assertThatThrownBy(() -> service.getMyLogs(null, null, null))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.LOGIN_REQUIRED));
    }

    @Test
    void 기록에_책_제목_표지를_붙인다() {
        ReadingLog a = log(1L, "9788936434120", 5, "좋았어요", NOW);
        ReadingLog b = log(2L, "9791190090018", 3, null, NOW.minusDays(1));
        when(readingLogRepository.findByMemberIdOrderByCreatedAtDescIdDesc(ME, PageRequest.of(0, 20)))
                .thenReturn(new PageImpl<>(List.of(a, b), PageRequest.of(0, 20), 2));
        when(bookRepository.findAllById(any())).thenReturn(List.of(
                Book.fromKakao("9788936434120", "소년이 온다", "한강", "창비", "https://img/1.jpg", null, null, null,
                        null, NOW),
                Book.fromKakao("9791190090018", "불편한 편의점", "김호연", "나무옆의자", null, null, null, null, null,
                        NOW)));

        PageResponse<ReadingLogItemResponse> res = service.getMyLogs(ME, null, null);

        assertThat(res.totalCount()).isEqualTo(2);
        assertThat(res.items()).extracting(ReadingLogItemResponse::title).containsExactly("소년이 온다", "불편한 편의점");
        assertThat(res.items().get(0).coverUrl()).isEqualTo("https://img/1.jpg");
        assertThat(res.items().get(1).review()).isNull();                  // 별점만 남긴 책도 서재에는 있음
        assertThat(res.items().get(0).createdAt().toString()).isEqualTo("2026-11-25T20:00+09:00");
    }

    @Test
    void size_0이면_권수만() {
        when(readingLogRepository.countByMemberId(ME)).thenReturn(12L);

        PageResponse<ReadingLogItemResponse> res = service.getMyLogs(ME, 0, 0);

        assertThat(res.items()).isEmpty();
        assertThat(res.totalCount()).isEqualTo(12);
        verify(readingLogRepository, never()).findByMemberIdOrderByCreatedAtDescIdDesc(anyLong(), any());
    }

    @Test
    void 내_서재_요약은_권수와_평균() {
        when(readingLogRepository.countByMemberId(ME)).thenReturn(3L);
        when(readingLogRepository.averageRatingByMember(ME)).thenReturn(4.3333);

        assertThat(service.librarySummary(ME)).isEqualTo(new MeResponse.Library(3, 4.3));
    }

    @Test
    void 아직_읽은_책이_없으면_0권_null() {
        when(readingLogRepository.countByMemberId(ME)).thenReturn(0L);
        when(readingLogRepository.averageRatingByMember(ME)).thenReturn(null);

        assertThat(service.librarySummary(ME)).isEqualTo(MeResponse.Library.EMPTY);
    }

    private static ReadingLog log(Long id, String isbn13, int rating, String review, LocalDateTime createdAt) {
        ReadingLog log = ReadingLog.create(null, isbn13, rating, review, createdAt);
        ReflectionTestUtils.setField(log, "id", id);
        return log;
    }
}
