package com.mercury.backend.genre.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.genre.domain.Genre;
import com.mercury.backend.genre.domain.GenreKdc;
import com.mercury.backend.genre.domain.GenreKeyword;
import com.mercury.backend.genre.dto.GenreAdminView;
import com.mercury.backend.genre.dto.GenreCreateRequest;
import com.mercury.backend.genre.dto.GenreEditRequest;
import com.mercury.backend.genre.dto.KeywordCreateRequest;
import com.mercury.backend.genre.dto.KeywordEditRequest;
import com.mercury.backend.genre.repository.GenreKdcRepository;
import com.mercury.backend.genre.repository.GenreKeywordRepository;
import com.mercury.backend.genre.repository.GenreRepository;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

/*
 * [8.3] 관리자 장르 A5 (API-ADM-14, ADM-06 ①) + [5단계] 장르별 키워드 칩 (API-ADM-22, ADM-06 ②)
 * 7.1 GenreService(마법사가 읽기)와 따로 둔 이유: GenreServiceTest가 GenreService를 저장소 2개로 만들어서,
 *   저장소를 더 받게 바꾸면 7.1 테스트를 고쳐야 해요. 읽기(누구나)와 고치기(관리자)를 나누면 서로 안 건드려요
 *
 * 바꾸면 마법사에 바로 보여요: GenreService가 캐시 없이 매번 DB에서 읽어서 (7.1 주석)
 */
@Service
@RequiredArgsConstructor
public class GenreAdminService {

    static final int MAX_KDC = 10;                                           // 한 장르 KDC 앞자리 최대 10개 [제안]
    private static final Pattern KDC = Pattern.compile("[0-9]{1,3}");      // schema.sql CHECK와 같은 규칙
    private static final Pattern CONTROL = Pattern.compile("\\p{Cntrl}");   // 줄바꿈·탭 같은 안 보이는 글자

    private final GenreRepository genreRepository;
    private final GenreKdcRepository genreKdcRepository;
    private final GenreKeywordRepository genreKeywordRepository;
    private final Clock clock;

    /* GET /api/admin/genres → 마법사 버튼 순서대로 전부 (12개뿐이라 쪽 나누기 없음) */
    @Transactional(readOnly = true)
    public List<GenreAdminView> list() {
        Map<Integer, List<String>> kdc = genreKdcRepository.findAllByOrderByGenreIdAscKdcPrefixAsc().stream()
                .collect(Collectors.groupingBy(GenreKdc::getGenreId,
                        Collectors.mapping(GenreKdc::getKdcPrefix, Collectors.toList())));
        Map<Integer, Long> chips = genreKeywordRepository.findAll().stream()
                .collect(Collectors.groupingBy(GenreKeyword::getGenreId, Collectors.counting()));
        return genreRepository.findAllByOrderBySortOrderAscIdAsc().stream()
                .map(g -> new GenreAdminView(g, kdc.getOrDefault(g.getId(), List.of()),
                        chips.getOrDefault(g.getId(), 0L).intValue()))
                .toList();
    }

    /* POST: 이름이 이미 있으면 409 DUPLICATED {field:"name"} */
    @Transactional
    public GenreAdminView create(GenreCreateRequest req, Long adminId) {
        String name = cleanText(req.name(), 20, "name");
        if (genreRepository.existsByName(name)) {
            throw duplicated("name");
        }
        List<String> prefixes = cleanKdc(req.kdcPrefixes() == null ? List.of() : req.kdcPrefixes());
        int sortOrder = req.sortOrder() != null ? req.sortOrder() : genreRepository.findMaxSortOrder() + 1;

        Genre genre = genreRepository.saveAndFlush(Genre.create(name, sortOrder, adminId, now()));   // 지금 INSERT → id가 생김
        genreKdcRepository.saveAll(prefixes.stream().map(p -> GenreKdc.create(genre.getId(), p)).toList());
        // 응답의 앞자리는 목록(GET)과 같은 글자 순서로. 새 장르라 칩 0개 → 5단계 API로 칩을 넣어야 마법사에서 쓸 수 있음
        return new GenreAdminView(genre, prefixes.stream().sorted().toList(), 0);
    }

    /* PATCH: 보낸 칸만. kdcPrefixes를 보냈으면 통째로 바꿈 */
    @Transactional
    public GenreAdminView edit(Integer id, GenreEditRequest req, Long adminId) {
        if (req.isEmpty()) {
            throw invalid("body");
        }
        Genre genre = genreRepository.findById(id).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        String name = req.name() == null ? null : cleanText(req.name(), 20, "name");
        if (name != null && genreRepository.existsByNameAndIdNot(name, id)) {
            throw duplicated("name");
        }
        List<String> prefixes = req.kdcPrefixes() == null ? null : cleanKdc(req.kdcPrefixes());

        genre.edit(name, req.sortOrder(), adminId, now());
        if (prefixes != null) {
            genreKdcRepository.deleteByGenreId(id);                 // 1/2 지우기 (쿼리라 바로 나감)
            genreKdcRepository.saveAll(prefixes.stream().map(p -> GenreKdc.create(id, p)).toList());   // 2/2 넣기
        }
        genreRepository.flush();
        List<String> saved = genreKdcRepository.findByGenreIdOrderByKdcPrefixAsc(id).stream()
                .map(GenreKdc::getKdcPrefix).toList();               // DB에 들어간 그대로 다시 읽어서 응답에
        return new GenreAdminView(genre, saved, genreKeywordRepository.countByGenreId(id));
    }

    /* ===== [5단계] 키워드 칩 (ADM-22) ===== */

    /* GET /api/admin/genres/{id}/keywords: 없는 장르면 404 */
    @Transactional(readOnly = true)
    public List<GenreKeyword> keywords(Integer genreId) {
        findGenre(genreId);
        return genreKeywordRepository.findByGenreIdOrderBySortOrderAscIdAsc(genreId);
    }

    /* POST /api/admin/genres/{id}/keywords: 같은 장르에 같은 칩이 있으면 409 DUPLICATED {field:"keyword"} */
    @Transactional
    public GenreKeyword addKeyword(Integer genreId, KeywordCreateRequest req, Long adminId) {
        findGenre(genreId);
        String keyword = cleanText(req.keyword(), 30, "keyword");
        if (genreKeywordRepository.existsByGenreIdAndKeyword(genreId, keyword)) {
            throw duplicated("keyword");
        }
        int sortOrder = req.sortOrder() != null ? req.sortOrder() : genreKeywordRepository.findMaxSortOrder(genreId) + 1;
        return genreKeywordRepository.saveAndFlush(GenreKeyword.create(genreId, keyword, sortOrder, adminId, now()));
    }

    /* PATCH /api/admin/genre-keywords/{id}: 보낸 칸만 */
    @Transactional
    public GenreKeyword editKeyword(Integer id, KeywordEditRequest req, Long adminId) {
        if (req.isEmpty()) {
            throw invalid("body");
        }
        GenreKeyword chip = findKeyword(id);
        String keyword = req.keyword() == null ? null : cleanText(req.keyword(), 30, "keyword");
        if (keyword != null && genreKeywordRepository.existsByGenreIdAndKeywordAndIdNot(chip.getGenreId(), keyword, id)) {
            throw duplicated("keyword");
        }
        chip.edit(keyword, req.sortOrder(), adminId, now());
        genreKeywordRepository.flush();
        return chip;
    }

    /*
     * DELETE /api/admin/genre-keywords/{id}
     * 그 장르의 마지막 칩이면 400 {field:"lastKeyword"} [제안]
     *   이유: 칩이 0개인 장르를 마법사에서 고르면 2/5 단계(키워드 1~5개 고르기)를 못 넘어가요(AI-02 검사)
     *   바꾸고 싶으면 새 칩을 먼저 넣고 옛 칩을 지우면 돼요
     */
    @Transactional
    public void deleteKeyword(Integer id) {
        GenreKeyword chip = findKeyword(id);
        if (genreKeywordRepository.countByGenreId(chip.getGenreId()) <= 1) {
            throw invalid("lastKeyword");
        }
        genreKeywordRepository.delete(chip);
    }

    private Genre findGenre(Integer id) {
        return genreRepository.findById(id).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
    }

    private GenreKeyword findKeyword(Integer id) {
        return genreKeywordRepository.findById(id).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
    }

    /*
     * 장르 이름·칩 글자 정리 (5단계 칩도 씀)
     * 앞뒤 공백 빼기 → 비었거나 너무 길면 400, 줄바꿈 같은 안 보이는 글자가 있으면 400
     * 왜 안 보이는 글자를 막나: 장르 이름·칩은 AI 프롬프트에 그대로 들어가요(AI-05 ②). 줄바꿈이 끼면 프롬프트 줄이 깨져요
     */
    static String cleanText(String value, int max, String field) {
        String s = value == null ? "" : value.strip();
        if (s.isEmpty() || s.length() > max || CONTROL.matcher(s).find()) {
            throw invalid(field);
        }
        return s;
    }

    /* KDC 앞자리: 숫자 1~3자리만, 같은 값은 한 번, 최대 10개. 틀리면 400 {field:"kdcPrefixes"} */
    static List<String> cleanKdc(List<String> raw) {
        Set<String> out = new LinkedHashSet<>();
        for (String p : raw) {
            String s = p == null ? "" : p.strip();
            if (!KDC.matcher(s).matches()) {               // matches = 글자 전체가 규칙에 맞아야 (find와 다름)
                throw invalid("kdcPrefixes");
            }
            out.add(s);
        }
        if (out.size() > MAX_KDC) {
            throw invalid("kdcPrefixes");
        }
        return new ArrayList<>(out);
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    static BusinessException duplicated(String field) {
        return new BusinessException(ErrorCode.DUPLICATED, Map.of("field", field));
    }

    static BusinessException invalid(String field) {
        return new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", field));
    }
}
