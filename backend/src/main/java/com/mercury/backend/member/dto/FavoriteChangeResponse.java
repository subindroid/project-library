package com.mercury.backend.member.dto;

/* API-FAV-02·03 응답: { "libraryId": 12, "favorite": true } → 화면은 이 값으로 별 아이콘을 바꾸면 됨 [제안] */
public record FavoriteChangeResponse(Long libraryId, boolean favorite) {
}