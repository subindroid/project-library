package com.mercury.backend.readinglog.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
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
import com.mercury.backend.member.domain.AgeGroup;
import com.mercury.backend.member.domain.Gender;
import com.mercury.backend.member.domain.Member;
import com.mercury.backend.member.dto.MeResponse;
import com.mercury.backend.readinglog.domain.ReadingLog;
import com.mercury.backend.readinglog.domain.ReviewSort;
import com.mercury.backend.readinglog.dto.ReadingHistoryItem;
import com.mercury.backend.readinglog.dto.ReadingLogItemResponse;
import com.mercury.backend.readinglog.dto.RecentReviewResponse;
import com.mercury.backend.readinglog.dto.ReviewResponse;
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

    // ----- [6.6 3단계] BOOK-04 리뷰 전체 · BOOK-07 방금 올라온 리뷰 -----

    private static final String ISBN = "9788936434120";

    @Test
    void 리뷰_전체는_회원만() {
        assertThatThrownBy(() -> service.getBookReviews(ISBN, null, null, null, null))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.LOGIN_REQUIRED));
    }

    @Test
    void 정렬을_안_보내면_최신순_메서드를_내_번호와_함께_부른다() {
        ReadingLog mine = log(77L, ISBN, 5, "내 리뷰", NOW.minusDays(9), member("책읽는호롱이"));
        when(readingLogRepository.findReviewsLatest(ISBN, ME, PageRequest.of(0, 20)))
                .thenReturn(new PageImpl<>(List.of(mine), PageRequest.of(0, 20), 45));

        PageResponse<ReviewResponse> res = service.getBookReviews(ISBN, ME, null, null, null);

        assertThat(res.totalCount()).isEqualTo(45);
        assertThat(res.items()).extracting(ReviewResponse::authorName).containsExactly("책읽는호롱이");
    }

    @Test
    void 별점_낮은_순은_그_메서드로() {
        when(readingLogRepository.findReviewsRatingLow(eq(ISBN), eq(ME), any()))
                .thenReturn(new PageImpl<>(List.of()));

        service.getBookReviews(ISBN, ME, ReviewSort.RATING_LOW, 1, 20);

        verify(readingLogRepository).findReviewsRatingLow(ISBN, ME, PageRequest.of(1, 20));
        verify(readingLogRepository, never()).findReviewsLatest(any(), any(), any());
    }

    @Test
    void 전체_리뷰가_3개_미만이면_홈_리뷰는_빈_목록() {
        when(readingLogRepository.countByReviewIsNotNull()).thenReturn(2L);

        assertThat(service.getRecentReviews(ME, null)).isEmpty();
        verify(readingLogRepository, never()).findByReviewIsNotNullOrderByCreatedAtDescIdDesc(any());
    }

    @Test
    void 홈_리뷰_비회원은_가리고_회원은_보인다() {
        when(readingLogRepository.countByReviewIsNotNull()).thenReturn(3L);
        when(readingLogRepository.findByReviewIsNotNullOrderByCreatedAtDescIdDesc(PageRequest.of(0, 3)))
                .thenReturn(List.of(log(90L, ISBN, 4, "잔잔하게 남아요", NOW, member("책읽는곰"))));
        when(bookRepository.findAllById(any())).thenReturn(List.of(
                Book.fromKakao(ISBN, "소년이 온다", "한강", "창비", null, null, null, null, null, NOW)));

        List<RecentReviewResponse> guest = service.getRecentReviews(null, null);
        List<RecentReviewResponse> member = service.getRecentReviews(ME, null);

        assertThat(guest.get(0).review()).isNull();
        assertThat(guest.get(0).title()).isEqualTo("소년이 온다");
        assertThat(member.get(0).review()).isEqualTo("잔잔하게 남아요");
        assertThat(member.get(0).authorName()).isEqualTo("책읽는곰");
    }

    @Test
    void 홈_리뷰_size는_1부터_10까지() {
        assertThatThrownBy(() -> service.getRecentReviews(ME, 0)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.getRecentReviews(ME, 11)).isInstanceOf(BusinessException.class);
    }

    private static Member member(String nickname) {
        return Member.createLocal("a@b.c", "x", nickname, Gender.FEMALE, AgeGroup.TWENTIES, false, NOW);
    }

    private static ReadingLog log(Long id, String isbn13, int rating, String review, LocalDateTime createdAt) {
        return log(id, isbn13, rating, review, createdAt, null);
    }

    private static ReadingLog log(Long id, String isbn13, int rating, String review, LocalDateTime createdAt,
            Member member) {
        ReadingLog log = ReadingLog.create(member, isbn13, rating, review, createdAt);
        ReflectionTestUtils.setField(log, "id", id);
        return log;
    }

    @Test
    void AI에_넣을_독서_기록은_최근부터_제목_저자와_함께() {
        ReadingLog a = log(1L, "9788936434120", 5, "좋았어요", NOW);
        ReadingLog b = log(2L, "9791190090018", 2, null, NOW.minusDays(1));
        when(readingLogRepository.findAllByMemberIdOrderByCreatedAtDescIdDesc(ME)).thenReturn(List.of(a, b));
        when(bookRepository.findAllById(any())).thenReturn(List.of(
                Book.fromKakao("9788936434120", "소년이 온다", "한강", "창비", null, null, null, null, null, NOW),
                Book.fromKakao("9791190090018", "불편한 편의점", "김호연", "나무옆의자", null, null, null, null, null, NOW)));

        assertThat(service.historyForAi(ME)).containsExactly(
                new ReadingHistoryItem("9788936434120", "소년이 온다", "한강", 5, "좋았어요"),
                new ReadingHistoryItem("9791190090018", "불편한 편의점", "김호연", 2, null));
    }
}
