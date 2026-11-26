package com.mercury.backend.genre.dto;

import com.mercury.backend.genre.domain.Genre;

/* [7.1] API-COMMON-01 장르 한 개 { id, name } (승은 mocks/recommend.js의 genres와 같은 모양) */
public record GenreResponse(Integer id, String name) {

    public static GenreResponse from(Genre genre) {
        return new GenreResponse(genre.getId(), genre.getName());
    }
}