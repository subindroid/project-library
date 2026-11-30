package com.mercury.backend.genre.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.genre.domain.Genre;
import com.mercury.backend.genre.domain.GenreKeyword;
import com.mercury.backend.genre.dto.GenreChoice;
import com.mercury.backend.genre.dto.GenreKeywordGroupResponse;
import com.mercury.backend.genre.dto.GenreResponse;
import com.mercury.backend.genre.repository.GenreKeywordRepository;
import com.mercury.backend.genre.repository.GenreRepository;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

/*
 * [7.1] 마법사 장르·키워드 칩 (COMMON-01·04) + AI 추천 요청 값 검사 (AI-02)
 * 장르 12개·칩 55개뿐이라 매번 DB에서 읽어요 (캐시 안 함) [제안]
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GenreService {

    static final int MAX_GENRES = 3;       // AI-04 ② 주제 최대 3개
    static final int MAX_KEYWORDS = 5;     // AI-04 ③ 키워드 1~5개 (11/27 3 → 5, 장르는 3개 그대로)

    private final GenreRepository genreRepository;
    private final GenreKeywordRepository genreKeywordRepository;

    /* API-COMMON-01 장르 전부 (마법사 버튼 순서) */
    public List<GenreResponse> getGenres() {
        return genreRepository.findAllByOrderBySortOrderAscIdAsc().stream().map(GenreResponse::from).toList();
    }

    /*
     * API-COMMON-04 고른 장르들의 칩 (장르는 마법사 버튼 순서, 칩은 칩 순서)
     * genreIds: 1~3개, 같은 번호 두 번은 한 번으로, 없는 번호가 있으면 400 {field: genreIds}
     */
    public List<GenreKeywordGroupResponse> getKeywordGroups(List<Integer> genreIds) {
        List<Genre> genres = findChosen(genreIds);
        Map<Integer, List<String>> chips = chipsByGenre(genres);
        return genres.stream()
                .sorted(Comparator.comparingInt(Genre::getSortOrder).thenComparing(Genre::getId))
                .map(g -> new GenreKeywordGroupResponse(g.getId(), g.getName(), chips.getOrDefault(g.getId(), List.of())))
                .toList();
    }

    /*
     * AI-02 요청 값 검사 → AI에게 줄 이름들
     * ① 장르 1~3개, 다 있는 번호 ② 키워드 1~5개, 고른 장르의 칩 중 하나 (직접 쓴 글자는 못 들어옴 = 프롬프트 보호, NFR-07)
     */
    public GenreChoice checkChoice(List<Integer> genreIds, List<String> keywords) {
        List<Genre> genres = findChosen(genreIds);
        Set<String> allowed = new LinkedHashSet<>();
        chipsByGenre(genres).values().forEach(allowed::addAll);

        if (keywords == null || keywords.isEmpty() || keywords.size() > MAX_KEYWORDS) {
            throw invalid("keywords");
        }
        Set<String> picked = new LinkedHashSet<>(keywords);     // 같은 칩 두 번은 한 번으로
        if (!allowed.containsAll(picked)) {
            throw invalid("keywords");                          // 고른 장르의 칩이 아닌 글자
        }
        List<String> allGenres = genreRepository.findAllByOrderBySortOrderAscIdAsc().stream()
                .map(Genre::getName).toList();
        return new GenreChoice(genres.stream().map(Genre::getName).toList(), List.copyOf(picked), allGenres);
    }

    /* 고른 번호 → 장르 (고른 순서 그대로). 0개·4개 이상·없는 번호면 400 */
    private List<Genre> findChosen(List<Integer> genreIds) {
        if (genreIds == null || genreIds.isEmpty()) {
            throw invalid("genreIds");
        }
        Set<Integer> ids = new LinkedHashSet<>(genreIds);       // [1, 1, 3] → [1, 3]
        if (ids.size() > MAX_GENRES || ids.contains(null)) {
            throw invalid("genreIds");
        }
        Map<Integer, Genre> found = new LinkedHashMap<>();
        genreRepository.findAllById(ids).forEach(g -> found.put(g.getId(), g));
        List<Genre> result = new ArrayList<>();
        for (Integer id : ids) {
            Genre g = found.get(id);
            if (g == null) {
                throw invalid("genreIds");
            }
            result.add(g);
        }
        return result;
    }

    /* 장르 번호 → 칩 글자들 (칩 순서) */
    private Map<Integer, List<String>> chipsByGenre(List<Genre> genres) {
        List<Integer> ids = genres.stream().map(Genre::getId).toList();
        Map<Integer, List<String>> chips = new LinkedHashMap<>();
        for (GenreKeyword k : genreKeywordRepository.findByGenreIdInOrderBySortOrderAscIdAsc(ids)) {
            chips.computeIfAbsent(k.getGenreId(), id -> new ArrayList<>()).add(k.getKeyword());
        }
        return chips;
    }

    private static BusinessException invalid(String field) {
        return new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", field));
    }
}