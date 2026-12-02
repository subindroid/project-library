package com.mercury.backend.book.service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.mercury.backend.book.dto.BookSearchResponse;
import com.mercury.backend.external.kakao.KakaoBookClient;
import com.mercury.backend.external.kakao.KakaoBookDoc;
import com.mercury.backend.external.kakao.KakaoBookPage;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/*
 * [BOOK-06] API-BOOK-02 제목·저자 책 검색 (선택 기능, S14)
 * 카카오 책 검색 결과를 카카오 순서(정확도순) 그대로 보여 줘요 (REQ-BOOK-06 ①)
 * DB에는 아무것도 저장하지 않아요. 사용자가 책을 누르면 S12 책 상세(BOOK-03)가 그때 카카오에서 받아 저장해요
 * 카카오를 부를 때마다 KAKAO_BOOK 1 (7.4). 오늘 멈췄으면 카카오에 안 보내고 502 EXTERNAL_API_ERROR
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BookSearchService {

    static final int DEFAULT_SIZE = 20;   // 화면 S14 "20개씩"
    static final int MAX_SIZE = 50;       // 카카오 size 최대 50
    static final int MAX_PAGE = 49;       // 우리는 0부터, 카카오는 1부터 최대 50쪽 → 0~49
    static final int MAX_QUERY = 100;     // [제안] 검색어 최대 글자 수 (카카오는 따로 안 정함)

    private final KakaoBookClient kakaoBookClient;

    public BookSearchResponse search(String query, Integer page, Integer size) {
        // ① 입력 검사 (카카오를 부르기 전에 → 틀린 요청은 몫을 안 써요)
        String q = query == null ? "" : query.strip();      // strip = 앞뒤 빈칸 지우기 (전각 빈칸도)
        if (q.isEmpty() || q.length() > MAX_QUERY) {
            throw invalid("query");
        }
        int p = page == null ? 0 : page;
        int s = size == null ? DEFAULT_SIZE : size;
        if (p < 0 || p > MAX_PAGE) {
            throw invalid("page");
        }
        if (s < 1 || s > MAX_SIZE) {
            throw invalid("size");
        }

        // ② 카카오 키가 없으면 (내 PC .env 빠뜨림) 사용자에겐 "잠시 뒤에" 502, 로그로 원인을 남겨요
        if (!kakaoBookClient.hasKey()) {
            log.warn("책 검색: 카카오 키(KAKAO_REST_API_KEY)가 비어 있어요");
            throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR);
        }

        // ③ 카카오 한 번 (우리 page 0 = 카카오 page 1). 실패·오늘 멈춤이면 여기서 502가 올라가요
        KakaoBookPage result = kakaoBookClient.searchBooks(q, p + 1, s);

        // ④ 한 줄씩 바꾸기. ISBN 13자리가 없는 책(전자책 코드 등)은 S12로 못 가서 빼요. 같은 ISBN은 한 번만
        List<BookSearchResponse.Item> items = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (KakaoBookDoc doc : result.docs()) {
            String isbn13 = doc.isbn13();
            if (isbn13 == null || !seen.add(isbn13)) {      // add는 처음 넣을 때만 true
                continue;
            }
            items.add(new BookSearchResponse.Item(isbn13, doc.title(), author(doc), blank(doc.publisher()),
                    blank(doc.thumbnail())));
        }

        // ⑤ 다음 쪽: 카카오가 마지막이 아니라고 했고, 우리 쪽 번호가 끝(49)이 아닐 때만
        boolean hasNext = !result.end() && p < MAX_PAGE;
        return new BookSearchResponse(q, items, p, s, result.pageableCount(), hasNext);
    }

    /* 저자 여러 명은 ", "로 (규칙 B2, BookDetailService와 같음). 없으면 null */
    private static String author(KakaoBookDoc doc) {
        return doc.authors() == null || doc.authors().isEmpty() ? null : String.join(", ", doc.authors());
    }

    /* 빈 글자("")는 null로 → 화면은 null만 보면 돼요 (카카오는 표지가 없으면 ""를 줘요) */
    private static String blank(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private static BusinessException invalid(String field) {
        return new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", field));
    }
}
