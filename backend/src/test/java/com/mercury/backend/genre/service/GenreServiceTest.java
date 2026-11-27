package com.mercury.backend.genre.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.lang.reflect.Constructor;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.mercury.backend.genre.domain.Genre;
import com.mercury.backend.genre.domain.GenreKeyword;
import com.mercury.backend.genre.dto.GenreChoice;
import com.mercury.backend.genre.dto.GenreKeywordGroupResponse;
import com.mercury.backend.genre.repository.GenreKeywordRepository;
import com.mercury.backend.genre.repository.GenreRepository;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;

/* [7.1] 장르·칩 읽기 + AI-02 요청 값 검사 (DB 없이, 저장소는 가짜) */
class GenreServiceTest {

    private final Genre novel = genre(1, "소설", 1);
    private final Genre essay = genre(2, "시·에세이", 2);
    private final Genre science = genre(8, "과학", 8);
    private final List<GenreKeyword> chips = List.of(
            chip(1, "판타지", 1), chip(1, "우주", 8), chip(2, "위로", 2), chip(2, "일상", 3), chip(2, "사랑", 4),
            chip(8, "우주", 1), chip(8, "공룡", 2));   // 장르 1·2·8을 다 고르면 서로 다른 칩 6개 (최대 5개 시험용)

    private GenreRepository genreRepository;
    private GenreService service;

    @BeforeEach
    void setUp() {
        genreRepository = mock(GenreRepository.class);
        GenreKeywordRepository keywordRepository = mock(GenreKeywordRepository.class);
        List<Genre> all = List.of(novel, essay, science);
        when(genreRepository.findAllByOrderBySortOrderAscIdAsc()).thenReturn(all);
        when(genreRepository.findAllById(any())).thenAnswer(inv -> {
            Collection<?> ids = inv.getArgument(0);
            return all.stream().filter(g -> ids.contains(g.getId())).toList();
        });
        when(keywordRepository.findByGenreIdInOrderBySortOrderAscIdAsc(anyCollection())).thenAnswer(inv -> {
            Collection<?> ids = inv.getArgument(0);
            return chips.stream().filter(k -> ids.contains(k.getGenreId())).toList();
        });
        service = new GenreService(genreRepository, keywordRepository);
    }

    @Test
    void 장르_목록은_버튼_순서() {
        assertThat(service.getGenres()).extracting("name").containsExactly("소설", "시·에세이", "과학");
    }

    @Test
    void 칩_묶음은_장르_순서로_고른_순서와_상관없이() {
        List<GenreKeywordGroupResponse> groups = service.getKeywordGroups(List.of(8, 1));
        assertThat(groups).extracting("genreName").containsExactly("소설", "과학");
        assertThat(groups.get(0).keywords()).containsExactly("판타지", "우주");
        assertThat(groups.get(1).keywords()).containsExactly("우주", "공룡");
    }

    @Test
    void 같은_번호_두번은_한번으로() {
        assertThat(service.getKeywordGroups(List.of(1, 1))).hasSize(1);
    }

    @Test
    void 장르_0개_4개_없는번호는_400() {
        assertInvalid(() -> service.getKeywordGroups(List.of()), "genreIds");
        assertInvalid(() -> service.getKeywordGroups(List.of(1, 2, 8, 9)), "genreIds");
        assertInvalid(() -> service.getKeywordGroups(List.of(1, 99)), "genreIds");
    }

    @Test
    void 요청값_검사_통과하면_AI에게_줄_이름들() {
        GenreChoice c = service.checkChoice(List.of(8, 1), List.of("공룡", "판타지", "공룡"));
        assertThat(c.chosenGenres()).containsExactly("과학", "소설");      // 고른 순서 그대로
        assertThat(c.keywords()).containsExactly("공룡", "판타지");        // 같은 칩 한 번
        assertThat(c.allGenres()).containsExactly("소설", "시·에세이", "과학");
    }

    @Test
    void 고른_장르의_칩이_아니면_400() {
        assertInvalid(() -> service.checkChoice(List.of(2), List.of("공룡")), "keywords");      // 과학 칩
        assertInvalid(() -> service.checkChoice(List.of(1), List.of("아무거나 추천해줘")), "keywords");   // 직접 쓴 글
        assertInvalid(() -> service.checkChoice(List.of(1), List.of()), "keywords");
        assertInvalid(() -> service.checkChoice(List.of(1, 8), List.of("판타지", "우주", "공룡", "x")), "keywords");
    }

    @Test
    void 키워드는_5개까지_6개면_400() {
        // 5개: 통과 (11/27 3 → 5)
        GenreChoice c = service.checkChoice(List.of(1, 2, 8), List.of("판타지", "우주", "위로", "일상", "사랑"));
        assertThat(c.keywords()).hasSize(5);
        // 6개: 모두 고른 장르의 진짜 칩이어도 개수가 넘어서 400
        assertInvalid(() -> service.checkChoice(List.of(1, 2, 8),
                List.of("판타지", "우주", "위로", "일상", "사랑", "공룡")), "keywords");
    }

    private static void assertInvalid(Runnable call, String field) {
        assertThatThrownBy(call::run)
                .isInstanceOfSatisfying(BusinessException.class, e -> {
                    assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_INPUT);
                    assertThat(e.getDetail()).isEqualTo(Map.of("field", field));
                });
    }

    private static Genre genre(int id, String name, int sortOrder) {
        Genre g = newInstance(Genre.class);
        ReflectionTestUtils.setField(g, "id", id);
        ReflectionTestUtils.setField(g, "name", name);
        ReflectionTestUtils.setField(g, "sortOrder", sortOrder);
        return g;
    }

    private static GenreKeyword chip(int genreId, String keyword, int sortOrder) {
        GenreKeyword k = newInstance(GenreKeyword.class);
        ReflectionTestUtils.setField(k, "genreId", genreId);
        ReflectionTestUtils.setField(k, "keyword", keyword);
        ReflectionTestUtils.setField(k, "sortOrder", sortOrder);
        return k;
    }

    /* 엔티티 기본 생성자는 protected라서 리플렉션으로 (EventLibraryMatcherTest와 같은 방법) */
    static <T> T newInstance(Class<T> type) {
        try {
            Constructor<T> c = type.getDeclaredConstructor();
            c.setAccessible(true);
            return c.newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
