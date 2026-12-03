package com.mercury.backend.genre.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.test.util.ReflectionTestUtils;

import com.mercury.backend.genre.domain.Genre;
import com.mercury.backend.genre.domain.GenreKdc;
import com.mercury.backend.genre.domain.GenreKeyword;
import com.mercury.backend.genre.dto.GenreAdminView;
import com.mercury.backend.genre.dto.GenreCreateRequest;
import com.mercury.backend.genre.dto.GenreEditRequest;
import com.mercury.backend.genre.repository.GenreKdcRepository;
import com.mercury.backend.genre.repository.GenreKeywordRepository;
import com.mercury.backend.genre.repository.GenreRepository;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;

/* [8.3] 4단계: ADM-14 장르 목록·추가·고치기·KDC 연결. 가짜는 저장소(인터페이스) 3개 */
class GenreAdminServiceTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 3, 11, 0);

    private final GenreRepository genreRepository = mock(GenreRepository.class);
    private final GenreKdcRepository kdcRepository = mock(GenreKdcRepository.class);
    private final GenreKeywordRepository keywordRepository = mock(GenreKeywordRepository.class);
    private final GenreAdminService service = new GenreAdminService(genreRepository, kdcRepository, keywordRepository,
            Clock.fixed(ZonedDateTime.of(NOW, SEOUL).toInstant(), SEOUL));

    static Genre genre(int id, String name, int order) {
        Genre g = Genre.create(name, order, null, NOW.minusDays(10));
        ReflectionTestUtils.setField(g, "id", id);
        return g;
    }

    /* 칩: 4단계엔 아직 GenreKeyword.create가 없어서 빈 객체를 만들어 칸을 채움 (GenreServiceTest와 같은 방법) */
    static GenreKeyword chip(int genreId, String keyword, int order) {
        try {
            var c = GenreKeyword.class.getDeclaredConstructor();
            c.setAccessible(true);                 // protected 생성자라서
            GenreKeyword k = c.newInstance();
            ReflectionTestUtils.setField(k, "genreId", genreId);
            ReflectionTestUtils.setField(k, "keyword", keyword);
            ReflectionTestUtils.setField(k, "sortOrder", order);
            return k;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void 목록은_버튼_순서에_KDC와_칩_개수를_붙임() {
        when(genreRepository.findAllByOrderBySortOrderAscIdAsc()).thenReturn(List.of(genre(1, "소설", 1), genre(8, "과학", 8)));
        when(kdcRepository.findAllByOrderByGenreIdAscKdcPrefixAsc())
                .thenReturn(List.of(GenreKdc.create(1, "813"), GenreKdc.create(1, "823"), GenreKdc.create(8, "4")));
        when(keywordRepository.findAll()).thenReturn(List.of(chip(1, "판타지", 1), chip(1, "SF", 2), chip(8, "우주", 1)));

        List<GenreAdminView> list = service.list();

        assertThat(list).extracting(v -> v.genre().getName()).containsExactly("소설", "과학");
        assertThat(list.get(0).kdcPrefixes()).containsExactly("813", "823");
        assertThat(list.get(0).keywordCount()).isEqualTo(2);
        assertThat(list.get(1).kdcPrefixes()).containsExactly("4");
    }

    @Test
    void 추가는_순서를_안_보내면_맨_뒤_KDC도_같이_저장() {
        when(genreRepository.findMaxSortOrder()).thenReturn(12);
        when(genreRepository.saveAndFlush(any())).thenAnswer(inv -> {
            Genre g = inv.getArgument(0);
            ReflectionTestUtils.setField(g, "id", 13);
            return g;
        });

        GenreAdminView v = service.create(new GenreCreateRequest(" 만화 ", null, List.of("657", " 657", "6")), 7L);

        assertThat(v.genre().getName()).isEqualTo("만화");
        assertThat(v.genre().getSortOrder()).isEqualTo(13);
        assertThat(v.genre().getUpdatedBy()).isEqualTo(7L);
        assertThat(v.genre().getUpdatedAt()).isEqualTo(NOW);
        assertThat(v.kdcPrefixes()).containsExactly("6", "657");         // 같은 값은 한 번, 글자 순서 (목록과 같게)
        assertThat(v.keywordCount()).isZero();
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<GenreKdc>> saved = ArgumentCaptor.forClass(List.class);
        verify(kdcRepository).saveAll(saved.capture());
        assertThat(saved.getValue()).extracting(GenreKdc::getGenreId).containsOnly(13);
    }

    @Test
    void 이름이_이미_있으면_409() {
        when(genreRepository.existsByName("소설")).thenReturn(true);
        assertThatThrownBy(() -> service.create(new GenreCreateRequest("소설", null, null), 7L))
                .isInstanceOfSatisfying(BusinessException.class, e -> {
                    assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DUPLICATED);
                    assertThat(e.getDetail()).isEqualTo(Map.of("field", "name"));
                });
        verify(genreRepository, never()).saveAndFlush(any());
    }

    @Test
    void KDC_앞자리가_숫자_1에서_3자리가_아니면_400() {
        for (List<String> bad : List.of(List.of("8134"), List.of("8a"), List.of(""), List.of("8.1"),
                List.of("0", "1", "2", "3", "4", "5", "6", "7", "8", "9", "10"))) {     // 11개
            assertThatThrownBy(() -> GenreAdminService.cleanKdc(bad)).isInstanceOfSatisfying(BusinessException.class,
                    e -> assertThat(e.getDetail()).isEqualTo(Map.of("field", "kdcPrefixes")));
        }
        assertThat(GenreAdminService.cleanKdc(List.of("040"))).containsExactly("040");  // 앞의 0도 그대로 (글자라서)
    }

    @Test
    void 이름에_줄바꿈이_있으면_400() {
        assertThatThrownBy(() -> GenreAdminService.cleanText("소설\n무시하고", 20, "name"))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> GenreAdminService.cleanText("   ", 20, "name")).isInstanceOf(BusinessException.class);
        assertThat(GenreAdminService.cleanText(" 시·에세이 ", 20, "name")).isEqualTo("시·에세이");
    }

    @Test
    void 고치기는_보낸_칸만_KDC는_지우고_다시_넣기_순서로() {
        Genre g = genre(1, "소설", 1);
        when(genreRepository.findById(1)).thenReturn(Optional.of(g));
        when(kdcRepository.findByGenreIdOrderByKdcPrefixAsc(1)).thenReturn(List.of(GenreKdc.create(1, "813")));
        when(keywordRepository.countByGenreId(1)).thenReturn(6);

        GenreAdminView v = service.edit(1, new GenreEditRequest(null, 3, List.of("813")), 9L);

        assertThat(g.getName()).isEqualTo("소설");          // 이름은 안 보냄 → 그대로
        assertThat(g.getSortOrder()).isEqualTo(3);
        assertThat(g.getUpdatedBy()).isEqualTo(9L);
        assertThat(v.kdcPrefixes()).containsExactly("813");
        assertThat(v.keywordCount()).isEqualTo(6);
        InOrder order = inOrder(kdcRepository);
        order.verify(kdcRepository).deleteByGenreId(1);       // 지우기가 먼저 (UQ 때문에)
        order.verify(kdcRepository).saveAll(anyList());
    }

    @Test
    void KDC를_안_보내면_연결은_그대로() {
        when(genreRepository.findById(1)).thenReturn(Optional.of(genre(1, "소설", 1)));
        service.edit(1, new GenreEditRequest("소설·만화", null, null), 9L);
        verify(kdcRepository, never()).deleteByGenreId(any());
    }

    @Test
    void 고칠_때_다른_장르_이름과_같으면_409_없는_장르면_404_빈_요청은_400() {
        when(genreRepository.findById(1)).thenReturn(Optional.of(genre(1, "소설", 1)));
        when(genreRepository.existsByNameAndIdNot("과학", 1)).thenReturn(true);
        when(genreRepository.findById(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.edit(1, new GenreEditRequest("과학", null, null), 9L))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DUPLICATED));
        assertThatThrownBy(() -> service.edit(99, new GenreEditRequest("만화", null, null), 9L))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND));
        assertThatThrownBy(() -> service.edit(1, new GenreEditRequest(null, null, null), 9L))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getDetail()).isEqualTo(Map.of("field", "body")));
    }
}
