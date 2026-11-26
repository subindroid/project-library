package com.mercury.backend.genre.dto;

import java.util.List;

/*
 * [7.1] API-COMMON-04 장르 하나의 칩 묶음 { genreId, genreName, keywords: ["우주", ...] }
 * 모양은 승은 recommendApi.js가 가정한 그대로예요 (명세에 모양이 없어서 승은 가정을 확정으로 [제안])
 */
public record GenreKeywordGroupResponse(Integer genreId, String genreName, List<String> keywords) {
}