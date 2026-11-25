package com.mercury.backend.book.service;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

import com.mercury.backend.external.kakao.KakaoBookDoc;

/*
 * [6.5] 카카오 제목 검색 결과에서 "같은 책의 다른 판" 1개 고르기 (규칙 B9)
 * 같은 책 = 괄호를 뺀 제목이 똑같고 + 저자가 똑같음
 * 빼는 것 = 대표 책 자신, ISBN 13자리가 없는 것(전자책 코드 등), 세트·합본·큰글자·외국어판
 * 여러 개면 카카오 결과에서 먼저 나온 것 하나
 * 전부 static: DB·외부 API를 안 봐서 단위 테스트가 쉬움 (EditionPickerTest)
 */
final class EditionPicker {

    private static final Pattern BRACKETS = Pattern.compile("\\([^)]*\\)|\\[[^]]*]");    // (특별판) [큰글자] 같은 것
    private static final List<String> EXCLUDE_WORDS = List.of("세트", "합본", "큰글자", "큰 글자", "영문판", "영어판", "원서");

    private EditionPicker() {
    }

    static Optional<String> pick(String mainIsbn13, String mainTitle, String mainAuthor, List<KakaoBookDoc> results) {
        String title = normalizeTitle(mainTitle);
        String author = normalizeAuthor(mainAuthor);
        if (title.isEmpty()) {
            return Optional.empty();
        }
        for (KakaoBookDoc doc : results) {
            String isbn = doc.isbn13();
            if (isbn == null || isbn.equals(mainIsbn13)) {
                continue;                                         // 대표 자신, 전자책 코드
            }
            if (doc.title() == null || EXCLUDE_WORDS.stream().anyMatch(doc.title()::contains)) {
                continue;                                         // 세트·합본·큰글자·외국어판
            }
            String docAuthor = doc.authors() == null ? "" : String.join(", ", doc.authors());
            if (normalizeTitle(doc.title()).equals(title) && normalizeAuthor(docAuthor).equals(author)) {
                return Optional.of(isbn);
            }
        }
        return Optional.empty();
    }

    /* "미움받을 용기(200만 부 기념 스페셜 에디션)" → "미움받을용기" (괄호 안과 띄어쓰기 빼기) */
    static String normalizeTitle(String title) {
        if (title == null) {
            return "";
        }
        return BRACKETS.matcher(title).replaceAll("").replaceAll("\\s+", "");
    }

    /* 카카오에 보낼 검색어: 괄호 안만 빼고 띄어쓰기는 그대로 "미움받을 용기(특별판)" → "미움받을 용기" */
    static String normalizeTitleForSearch(String title) {
        if (title == null) {
            return "";
        }
        return BRACKETS.matcher(title).replaceAll("").strip();
    }

    /* "기시미 이치로, 고가 후미타케" → "기시미이치로,고가후미타케" */
    static String normalizeAuthor(String author) {
        return author == null ? "" : author.replaceAll("\\s+", "");
    }
}
