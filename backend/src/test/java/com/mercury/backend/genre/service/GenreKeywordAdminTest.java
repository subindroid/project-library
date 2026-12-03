package com.mercury.backend.genre.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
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
import org.springframework.test.util.ReflectionTestUtils;

import com.mercury.backend.genre.domain.Genre;
import com.mercury.backend.genre.domain.GenreKeyword;
import com.mercury.backend.genre.dto.KeywordCreateRequest;
import com.mercury.backend.genre.dto.KeywordEditRequest;
import com.mercury.backend.genre.repository.GenreKdcRepository;
import com.mercury.backend.genre.repository.GenreKeywordRepository;
import com.mercury.backend.genre.repository.GenreRepository;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;

/* [8.3] 5단계: ADM-22 장르별 키워드 칩. 가짜는 저장소(인터페이스) 3개 */
class GenreKeywordAdminTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 4, 15, 0);

    private final GenreRepository genreRepository = mock(GenreRepository.class);
    private final GenreKeywordRepository keywordRepository = mock(GenreKeywordRepository.class);
    private final GenreAdminService service = new GenreAdminService(genreRepository, mock(GenreKdcRepository.class),
            keywordRepository, Clock.fixed(ZonedDateTime.of(NOW, SEOUL).toInstant(), SEOUL));

    private static GenreKeyword chip(int id, int genreId, String keyword, int order) {
        GenreKeyword k = GenreKeyword.create(genreId, keyword, order, null, NOW.minusDays(10));
        ReflectionTestUtils.setField(k, "id", id);
        return k;
    }

    private void genreExists(int id) {
        Genre g = Genre.create("과학", 8, null, NOW.minusDays(10));
        ReflectionTestUtils.setField(g, "id", id);
        when(genreRepository.findById(id)).thenReturn(Optional.of(g));
    }

    @Test
    void 칩_추가는_순서를_안_보내면_그_장르_맨_뒤() {
        genreExists(8);
        when(keywordRepository.findMaxSortOrder(8)).thenReturn(5);
        when(keywordRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        GenreKeyword k = service.addKeyword(8, new KeywordCreateRequest(" 블랙홀 ", null), 7L);

        assertThat(k.getGenreId()).isEqualTo(8);
        assertThat(k.getKeyword()).isEqualTo("블랙홀");
        assertThat(k.getSortOrder()).isEqualTo(6);
        assertThat(k.getUpdatedBy()).isEqualTo(7L);
        assertThat(k.getUpdatedAt()).isEqualTo(NOW);
    }

    @Test
    void 같은_장르에_같은_칩이면_409_다른_장르면_괜찮음() {
        genreExists(8);
        when(keywordRepository.existsByGenreIdAndKeyword(8, "우주")).thenReturn(true);
        assertThatThrownBy(() -> service.addKeyword(8, new KeywordCreateRequest("우주", null), 7L))
                .isInstanceOfSatisfying(BusinessException.class, e -> {
                    assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DUPLICATED);
                    assertThat(e.getDetail()).isEqualTo(Map.of("field", "keyword"));
                });
        verify(keywordRepository, never()).saveAndFlush(any());
    }

    @Test
    void 없는_장르에_칩을_넣거나_보면_404() {
        when(genreRepository.findById(99)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.keywords(99)).isInstanceOfSatisfying(BusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND));
        assertThatThrownBy(() -> service.addKeyword(99, new KeywordCreateRequest("x", null), 7L))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void 칩_고치기는_보낸_칸만() {
        GenreKeyword k = chip(30, 8, "우주", 1);
        when(keywordRepository.findById(30)).thenReturn(Optional.of(k));
        service.editKeyword(30, new KeywordEditRequest(null, 4), 9L);
        assertThat(k.getKeyword()).isEqualTo("우주");
        assertThat(k.getSortOrder()).isEqualTo(4);
        assertThat(k.getUpdatedBy()).isEqualTo(9L);

        when(keywordRepository.existsByGenreIdAndKeywordAndIdNot(8, "공룡", 30)).thenReturn(true);
        assertThatThrownBy(() -> service.editKeyword(30, new KeywordEditRequest("공룡", null), 9L))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DUPLICATED));
        assertThatThrownBy(() -> service.editKeyword(30, new KeywordEditRequest("줄\n바꿈", null), 9L))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getDetail()).isEqualTo(Map.of("field", "keyword")));
    }

    @Test
    void 마지막_칩은_못_지움() {
        GenreKeyword k = chip(30, 8, "우주", 1);
        when(keywordRepository.findById(30)).thenReturn(Optional.of(k));
        when(keywordRepository.countByGenreId(8)).thenReturn(1);
        assertThatThrownBy(() -> service.deleteKeyword(30)).isInstanceOfSatisfying(BusinessException.class,
                e -> assertThat(e.getDetail()).isEqualTo(Map.of("field", "lastKeyword")));
        verify(keywordRepository, never()).delete(any());

        when(keywordRepository.countByGenreId(8)).thenReturn(2);
        service.deleteKeyword(30);
        verify(keywordRepository).delete(k);
    }

    @Test
    void 칩_목록은_칩_순서_쿼리로() {
        genreExists(8);
        when(keywordRepository.findByGenreIdOrderBySortOrderAscIdAsc(8)).thenReturn(List.of(chip(1, 8, "우주", 1)));
        assertThat(service.keywords(8)).extracting(GenreKeyword::getKeyword).containsExactly("우주");
    }
}
