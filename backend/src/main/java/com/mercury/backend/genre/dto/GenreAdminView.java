package com.mercury.backend.genre.dto;

import java.util.List;

import com.mercury.backend.genre.domain.Genre;

/*
 * [8.3] 관리자 장르 한 개 = 장르 + KDC 앞자리들 + 칩 개수 (서비스 → admin/dto/AdminGenreResponse가 JSON으로)
 * 8.2 LibraryAdminView와 같은 생각: 표 3개에서 모은 걸 한 묶음으로 넘김
 */
public record GenreAdminView(Genre genre, List<String> kdcPrefixes, int keywordCount) {
}
