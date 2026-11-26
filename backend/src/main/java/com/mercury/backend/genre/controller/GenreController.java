package com.mercury.backend.genre.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.mercury.backend.genre.dto.GenreKeywordGroupResponse;
import com.mercury.backend.genre.dto.GenreResponse;
import com.mercury.backend.genre.service.GenreService;
import com.mercury.backend.global.common.ApiResponse;

import lombok.RequiredArgsConstructor;

/* [7.1] 마법사 장르·키워드 칩 (누구나. 마법사는 회원만 쓰지만 칩 목록은 비밀이 아니라서) */
@RestController
@RequiredArgsConstructor
public class GenreController {

    private final GenreService genreService;

    /* API-COMMON-01 GET /api/genres → [{ id, name }] */
    @GetMapping("/api/genres")
    public ApiResponse<List<GenreResponse>> getGenres() {
        return ApiResponse.ok(genreService.getGenres());
    }

    /*
     * API-COMMON-04 GET /api/genre-keywords?genreIds=1,3 → [{ genreId, genreName, keywords }]
     * "1,3"을 스프링이 [1, 3]으로 나눠 줘요. 빠지면 400 INVALID_INPUT, "a"처럼 숫자가 아니어도 400
     */
    @GetMapping("/api/genre-keywords")
    public ApiResponse<List<GenreKeywordGroupResponse>> getKeywordGroups(@RequestParam List<Integer> genreIds) {
        return ApiResponse.ok(genreService.getKeywordGroups(genreIds));
    }
}