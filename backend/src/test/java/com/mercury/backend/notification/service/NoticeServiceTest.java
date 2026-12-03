package com.mercury.backend.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.notification.domain.Notice;
import com.mercury.backend.notification.dto.NoticeCreateRequest;
import com.mercury.backend.notification.dto.NoticeEditRequest;
import com.mercury.backend.notification.repository.NoticeRepository;

/* [8.3] 1단계: 공지 (COMMON-05 누구나 + ADM-15 관리자). 가짜는 저장소(인터페이스) 1개만 */
class NoticeServiceTest {

    private final NoticeRepository repository = mock(NoticeRepository.class);
    private final NoticeService service = new NoticeService(repository);

    private static Notice notice(long id, boolean visible) {
        Notice n = Notice.create("제목" + id, "본문" + id, visible, 1L);
        ReflectionTestUtils.setField(n, "id", id);
        return n;
    }

    @Test
    void 공개_목록은_보이는_것만_찾는_쿼리로() {
        when(repository.findByVisibleTrueOrderByCreatedAtDescIdDesc(PageRequest.of(0, 1))).thenReturn(Page.empty());
        service.getPublicList(0, 1);                       // 홈: 최신 1개
        verify(repository).findByVisibleTrueOrderByCreatedAtDescIdDesc(PageRequest.of(0, 1));
    }

    @Test
    void 쪽_번호와_크기가_틀리면_400() {
        assertInvalid(() -> service.getPublicList(-1, 20), "page");
        assertInvalid(() -> service.getPublicList(0, 0), "size");
        assertInvalid(() -> service.getPublicList(0, 101), "size");
        assertInvalid(() -> service.adminSearch(null, 0, 101), "size");
    }

    @Test
    void 공개_상세는_숨겼거나_없으면_404() {
        when(repository.findByIdAndVisibleTrue(5L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.getPublic(5L))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.NOTICE_NOT_FOUND));
    }

    @Test
    void 관리자_검색어는_앞뒤_공백_빼고_빈칸이면_조건_없음() {
        when(repository.adminSearch(any(), any())).thenReturn(Page.empty());
        service.adminSearch("  점검 ", 0, 20);
        verify(repository).adminSearch(eq("점검"), any());
        service.adminSearch("   ", 0, 20);
        verify(repository).adminSearch(eq(null), any());
        assertInvalid(() -> service.adminSearch("가".repeat(51), 0, 20), "keyword");
    }

    @Test
    void 작성은_visible을_안_보내면_보이게_쓴_관리자를_적음() {
        when(repository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));
        Notice n = service.create(new NoticeCreateRequest("  점검 안내 ", "새벽 2시~4시\n점검해요", null), 7L);
        assertThat(n.getTitle()).isEqualTo("점검 안내");
        assertThat(n.getContent()).isEqualTo("새벽 2시~4시\n점검해요");   // 가운데 줄바꿈은 그대로
        assertThat(n.isVisible()).isTrue();
        assertThat(n.getCreatedBy()).isEqualTo(7L);
        assertThat(n.getUpdatedBy()).isNull();

        Notice hidden = service.create(new NoticeCreateRequest("t", "c", false), 7L);
        assertThat(hidden.isVisible()).isFalse();
    }

    @Test
    void 수정은_보낸_칸만_바꾸고_고친_관리자를_적음() {
        Notice n = notice(3, true);
        when(repository.findById(3L)).thenReturn(Optional.of(n));
        service.edit(3L, new NoticeEditRequest(null, null, false), 9L);   // 숨기기만
        assertThat(n.isVisible()).isFalse();
        assertThat(n.getTitle()).isEqualTo("제목3");
        assertThat(n.getContent()).isEqualTo("본문3");
        assertThat(n.getUpdatedBy()).isEqualTo(9L);
    }

    @Test
    void 수정에_아무것도_없거나_빈_글자면_400() {
        when(repository.findById(3L)).thenReturn(Optional.of(notice(3, true)));
        assertInvalid(() -> service.edit(3L, new NoticeEditRequest(null, null, null), 9L), "body");
        assertInvalid(() -> service.edit(3L, new NoticeEditRequest(" ", null, null), 9L), "title");
        assertInvalid(() -> service.edit(3L, new NoticeEditRequest(null, "", null), 9L), "content");
    }

    @Test
    void 없는_공지를_고치거나_지우면_404() {
        when(repository.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.edit(99L, new NoticeEditRequest("t", null, null), 1L))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.NOTICE_NOT_FOUND));
        assertThatThrownBy(() -> service.delete(99L)).isInstanceOf(BusinessException.class);
        verify(repository, never()).delete(any());
    }

    @Test
    void 삭제는_진짜로_지움() {
        Notice n = notice(4, false);                // 숨긴 공지도 지울 수 있음
        when(repository.findById(4L)).thenReturn(Optional.of(n));
        service.delete(4L);
        verify(repository).delete(n);
    }

    private static void assertInvalid(Runnable call, String field) {
        assertThatThrownBy(call::run).isInstanceOfSatisfying(BusinessException.class, e -> {
            assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_INPUT);
            assertThat(e.getDetail()).isEqualTo(Map.of("field", field));
        });
    }
}
