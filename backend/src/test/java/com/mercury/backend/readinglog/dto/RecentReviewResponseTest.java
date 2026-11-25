package com.mercury.backend.readinglog.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.mercury.backend.book.domain.Book;
import com.mercury.backend.member.domain.AgeGroup;
import com.mercury.backend.member.domain.Gender;
import com.mercury.backend.member.domain.Member;
import com.mercury.backend.member.domain.ProfileType;
import com.mercury.backend.readinglog.domain.ReadingLog;

/* [6.6] BOOK-07 한 줄: 비회원 가림, 60자 자르기, 탈퇴 회원 */
class RecentReviewResponseTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 25, 9, 10);
    private static final String ISBN = "9788936434120";
    private final Book book = Book.fromKakao(ISBN, "소년이 온다", "한강", "창비", "https://img/1.jpg", null, null, null,
            null, NOW);

    @Test
    void 회원에게는_글과_쓴_사람이_보인다() {
        RecentReviewResponse r = RecentReviewResponse.of(log(member("책읽는곰"), "잔잔하게 남아요"), book, true);

        assertThat(r.id()).isEqualTo(90L);
        assertThat(r.title()).isEqualTo("소년이 온다");
        assertThat(r.coverUrl()).isEqualTo("https://img/1.jpg");
        assertThat(r.authorName()).isEqualTo("책읽는곰");
        assertThat(r.authorProfile().type()).isEqualTo(ProfileType.HORONGI);
        assertThat(r.review()).isEqualTo("잔잔하게 남아요");
        assertThat(r.rating()).isEqualTo(4);
    }

    @Test
    void 비회원에게는_글_쓴_사람_프로필이_null() {
        RecentReviewResponse r = RecentReviewResponse.of(log(member("책읽는곰"), "잔잔하게 남아요"), book, false);

        assertThat(r.review()).isNull();
        assertThat(r.authorName()).isNull();
        assertThat(r.authorProfile()).isNull();
        // 표지·제목·별점·날짜·번호는 그대로 (#71 화면이 씀)
        assertThat(r.id()).isEqualTo(90L);
        assertThat(r.isbn13()).isEqualTo(ISBN);
        assertThat(r.title()).isEqualTo("소년이 온다");
        assertThat(r.rating()).isEqualTo(4);
        assertThat(r.createdAt()).isNotNull();
    }

    @Test
    void 탈퇴한_회원은_탈퇴한_회원으로() {
        Member gone = member("withdrawn_1");
        ReflectionTestUtils.setField(gone, "withdrawn", true);

        RecentReviewResponse r = RecentReviewResponse.of(log(gone, "좋았어요"), book, true);

        assertThat(r.authorName()).isEqualTo("탈퇴한 회원");
        assertThat(r.authorProfile().color()).isNull();
    }

    @Test
    void 글이_60자를_넘으면_60자_뒤에_말줄임표() {
        assertThat(RecentReviewResponse.preview("가".repeat(60))).isEqualTo("가".repeat(60));
        assertThat(RecentReviewResponse.preview("가".repeat(61))).isEqualTo("가".repeat(60) + "…");
    }

    @Test
    void 이모지를_반으로_자르지_않는다() {
        String text = "😀".repeat(61);
        assertThat(RecentReviewResponse.preview(text)).isEqualTo("😀".repeat(60) + "…");
    }

    private static Member member(String nickname) {
        return Member.createLocal("a@b.c", "x", nickname, Gender.FEMALE, AgeGroup.TWENTIES, false, NOW);
    }

    private static ReadingLog log(Member m, String review) {
        ReadingLog log = ReadingLog.create(m, ISBN, 4, review, NOW);
        ReflectionTestUtils.setField(log, "id", 90L);
        return log;
    }
}
