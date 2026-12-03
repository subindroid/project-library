package com.mercury.backend.book.dto;

import java.util.List;

/*
 * [BOOK-06] API-BOOK-02 제목·저자 책 검색 응답 data (S14 [제목·저자로] 탭)
 * { query, items, page, size, totalCount, hasNext }  ← 페이지 모양은 API 목록 0-2와 같고 hasNext만 더함
 * - query: 서버가 앞뒤 빈칸을 지운 검색어 (화면이 "'모순' 검색 결과"처럼 쓸 수 있게)
 * - totalCount: 카카오가 보여 줄 수 있는 책 수(대략). ISBN 없는 책을 빼서 실제 줄 수와 조금 다를 수 있어요
 * - hasNext: 다음 쪽이 있나 → 화면의 [더 보기]는 이걸로 (totalCount로 계산하지 말기)
 */
public record BookSearchResponse(
        String query,
        List<Item> items,
        int page,
        int size,
        long totalCount,
        boolean hasNext) {

    /* 한 줄: 누르면 S12 책 상세(/books/{isbn13}). 표지가 없으면 coverUrl = null → 화면 기본 표지 */
    public record Item(String isbn13, String title, String author, String publisher, String coverUrl) {
    }
}
