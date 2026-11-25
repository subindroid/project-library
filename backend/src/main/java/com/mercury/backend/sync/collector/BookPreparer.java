package com.mercury.backend.sync.collector;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.mercury.backend.book.domain.BookSource;
import com.mercury.backend.book.dto.BookHint;
import com.mercury.backend.book.dto.NewBookData;
import com.mercury.backend.book.service.BookQueryService;
import com.mercury.backend.external.kakao.KakaoBookClient;
import com.mercury.backend.external.kakao.KakaoBookDoc;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.sync.domain.IssueType;
import com.mercury.backend.sync.dto.IssueData;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/*
 * [6.4] 순위에 나온 책 중 처음 보는 책을 카카오로 찾아 둠 (규칙 P4)
 * 18개 목록에 같은 책이 많이 겹쳐서, ISBN 하나당 카카오는 한 번만 불러요
 * 카카오에서 못 찾거나 그 한 권 요청이 실패하면 정보나루 값으로 넣고 FIXED 한 줄
 */
@Slf4j
@Component
@RequiredArgsConstructor
class BookPreparer {

    private final BookQueryService bookQueryService;
    private final KakaoBookClient kakaoBookClient;

    record Prepared(List<NewBookData> newBooks, Map<String, BookHint> hints, List<IssueData> issues, int kakaoMissed) {
    }

    Prepared prepare(Collection<BookCandidate> candidates) {
        Map<String, BookCandidate> byIsbn = new LinkedHashMap<>();
        candidates.forEach(c -> byIsbn.putIfAbsent(c.isbn13(), c));

        Set<String> missing = bookQueryService.findMissing(byIsbn.keySet());
        if (!missing.isEmpty() && !kakaoBookClient.hasKey()) {
            // 키 없이 돌면 책 수백 권이 표지 없이 들어가요 → 수집을 실패로 (지난 데이터 유지)
            throw new IllegalStateException("카카오 키(KAKAO_REST_API_KEY)가 비어 있어서 새 책 정보를 받을 수 없어요.");
        }

        List<NewBookData> newBooks = new ArrayList<>();
        Map<String, BookHint> hints = new LinkedHashMap<>();
        List<IssueData> issues = new ArrayList<>();
        int missed = 0;
        for (BookCandidate c : byIsbn.values()) {
            if (!missing.contains(c.isbn13())) {
                hints.put(c.isbn13(), new BookHint(c.pubYear(), c.classNo(), c.className()));   // 이미 있는 책: 빈칸만 채움 (P5)
                continue;
            }
            Optional<KakaoBookDoc> kakao;
            try {
                kakao = kakaoBookClient.findByIsbn(c.isbn13());
            } catch (BusinessException e) {
                kakao = Optional.empty();
            }
            if (kakao.isPresent()) {
                KakaoBookDoc k = kakao.get();
                newBooks.add(new NewBookData(c.isbn13(), nvl(k.title(), c.title()), joinAuthors(k, c.author()),
                        nvl(k.publisher(), c.publisher()), blank(k.thumbnail()), blank(k.contents()),
                        c.pubYear(), c.classNo(), c.className(), BookSource.KAKAO));
            } else {
                missed++;
                newBooks.add(new NewBookData(c.isbn13(), c.title(), c.author(), c.publisher(), null, null,
                        c.pubYear(), c.classNo(), c.className(), BookSource.D4L));
                issues.add(new IssueData(IssueType.FIXED, "P4", c.isbn13(), c.title(), "카카오에서 못 찾아 정보나루 값으로 저장(표지 없음)"));
            }
        }
        log.info("새 책 {}권 (카카오 못 찾음 {}), 이미 있는 책 {}권", newBooks.size(), missed, hints.size());
        return new Prepared(newBooks, hints, issues, missed);
    }

    private static String joinAuthors(KakaoBookDoc k, String fallback) {
        if (k.authors() == null || k.authors().isEmpty()) {
            return fallback;
        }
        return String.join(", ", k.authors());   // 규칙 B2
    }

    private static String nvl(String a, String b) {
        return a == null || a.isBlank() ? b : a;
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s;
    }
}