package com.mercury.backend.member.dto;

/* [7.5] NOTI-01: "이 도서관을 이 회원이 즐겨찾기함" 한 쌍 */
public record FavoriteMember(Long libraryId, Long memberId) {
}
