package com.mercury.backend.readinglog.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.readinglog.domain.ForbiddenWord;
import com.mercury.backend.readinglog.repository.ForbiddenWordRepository;

/* [8.3] 3단계: ADM-21 금칙어 목록·추가·삭제. 가짜는 저장소(인터페이스) 1개 */
class ForbiddenWordAdminServiceTest {

    private final ForbiddenWordRepository repository = mock(ForbiddenWordRepository.class);
    private final ForbiddenWordAdminService service = new ForbiddenWordAdminService(repository);

    @Test
    void 추가는_공백_빼고_소문자로_저장하고_넣은_관리자를_적음() {
        when(repository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));
        ForbiddenWord w = service.add("  Ba Bo ", 7L);
        assertThat(w.getWord()).isEqualTo("babo");
        assertThat(w.getCreatedBy()).isEqualTo(7L);
        verify(repository).existsByWord("babo");          // 정리한 글자로 중복 확인
    }

    @Test
    void 이미_있으면_409_DUPLICATED() {
        when(repository.existsByWord("바보")).thenReturn(true);
        assertThatThrownBy(() -> service.add("바 보", 7L)).isInstanceOfSatisfying(BusinessException.class, e -> {
            assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DUPLICATED);
            assertThat(e.getDetail()).isEqualTo(Map.of("field", "word"));
        });
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void 거의_동시에_넣어서_DB가_막아도_409() {
        when(repository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("uq_forbidden_word_word"));
        assertThatThrownBy(() -> service.add("바보", 7L)).isInstanceOfSatisfying(BusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DUPLICATED));
    }

    @Test
    void 공백만이면_400() {
        assertThatThrownBy(() -> service.add(" \t ", 7L)).isInstanceOfSatisfying(BusinessException.class,
                e -> assertThat(e.getDetail()).isEqualTo(Map.of("field", "word")));
    }

    @Test
    void 추가하면_검사기가_바로_그_단어를_잡음() {
        // 캐시가 없어서 "추가 → 다음 검사"가 바로 이어지는지: 검사기도 같은 저장소를 읽음
        when(repository.findAll()).thenReturn(List.of(ForbiddenWord.create("babo", 7L)));
        assertThat(new ForbiddenWordChecker(repository).containsForbiddenWord("나는 BA BO")).isTrue();
    }

    @Test
    void 검색어도_같은_모양으로_정리() {
        when(repository.adminSearch(any(), any())).thenReturn(Page.empty());
        service.search(" AD min ", 0, 20);
        verify(repository).adminSearch(eq("admin"), any());
        service.search("", 0, 20);
        verify(repository).adminSearch(eq(null), any());
        assertThatThrownBy(() -> service.search(null, 0, 101)).isInstanceOf(BusinessException.class);
    }

    @Test
    void 없는_번호를_지우면_404() {
        when(repository.findById(5)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.delete(5)).isInstanceOfSatisfying(BusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND));
    }

    @Test
    void 있으면_지움() {
        ForbiddenWord w = ForbiddenWord.create("babo", null);
        when(repository.findById(5)).thenReturn(Optional.of(w));
        service.delete(5);
        verify(repository).delete(w);
    }
}
