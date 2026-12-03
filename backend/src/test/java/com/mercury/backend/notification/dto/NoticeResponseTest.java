package com.mercury.backend.notification.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.mercury.backend.notification.domain.Notice;

/* [8.3] 1단계: COMMON-05 응답 모양 = 승은 mocks/notices.js (시각에 +09:00) */
class NoticeResponseTest {

    private static Notice notice() {
        Notice n = Notice.create("서로 서비스 오픈 안내", "문을 열었어요.\n찾아보세요.", true, 1L);
        ReflectionTestUtils.setField(n, "id", 3L);
        ReflectionTestUtils.setField(n, "createdAt", LocalDateTime.of(2026, 11, 20, 10, 0));
        return n;
    }

    @Test
    void 목록_한_줄은_본문_없이() {
        NoticeListItemResponse r = NoticeListItemResponse.from(notice());
        assertThat(r.id()).isEqualTo(3L);
        assertThat(r.title()).isEqualTo("서로 서비스 오픈 안내");
        assertThat(r.createdAt()).hasToString("2026-11-20T10:00+09:00");
    }

    @Test
    void 상세는_본문까지() {
        NoticeDetailResponse r = NoticeDetailResponse.from(notice());
        assertThat(r.content()).isEqualTo("문을 열었어요.\n찾아보세요.");
        assertThat(r.createdAt().getOffset().getTotalSeconds()).isEqualTo(9 * 3600);
    }
}
