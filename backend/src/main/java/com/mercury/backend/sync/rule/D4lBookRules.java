package com.mercury.backend.sync.rule;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/*
 * [6.4] 정보나루 순위 응답 한 줄 정리 (데이터 점검 규칙 6-2 P1·P4·P6)
 * 전부 static: DB·외부 API를 안 보고 글자만 바꿔요 → 단위 테스트가 쉬움 (D4lBookRulesTest)
 */
public final class D4lBookRules {

    private static final Pattern ISBN13 = Pattern.compile("^97[89]\\d{10}$");   // book.isbn13 CHECK와 같음
    private static final Pattern YEAR = Pattern.compile("^\\d{4}$");

    // 저자 뒤·앞에 붙는 역할 글자 (정보나루 샘플에서 본 것: "지은이: 구병모", "한로로 (지은이)", "홍민정 동화 ;김재희 그림")
    private static final String ROLES = "지은이|지음|글|그림|글·그림|글/그림|옮긴이|옮김|엮은이|엮음|저|역|편|편저|동화|사진|감수|원작|기획|해설|만화";
    private static final Pattern ROLE_PREFIX = Pattern.compile("^(" + ROLES + ")\\s*:\\s*");
    private static final Pattern ROLE_PAREN = Pattern.compile("\\s*\\((" + ROLES + ")\\)");
    private static final Pattern ROLE_SUFFIX = Pattern.compile("\\s+(" + ROLES + ")$");

    private D4lBookRules() {
    }

    /* P1: ISBN 13자리(978·979로 시작)만 */
    public static boolean validIsbn13(String isbn13) {
        return isbn13 != null && ISBN13.matcher(isbn13.strip()).matches();
    }

    /* P6: "108" → 108. 숫자가 아니면 null (그 줄은 제외) */
    public static Integer toInt(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Integer.valueOf(value.strip());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /* 출판연도 "2025" → 2025. 4자리 숫자가 아니면 null (B3: 정보나루 값만 씀) */
    public static Integer toYear(String value) {
        return value != null && YEAR.matcher(value.strip()).matches() ? Integer.valueOf(value.strip()) : null;
    }

    /* P4: 제목은 " :" 앞만. "절창 :구병모 장편소설 " → "절창" */
    public static String cleanTitle(String bookname) {
        if (bookname == null) {
            return null;
        }
        int cut = bookname.indexOf(" :");
        String title = (cut >= 0 ? bookname.substring(0, cut) : bookname).strip();
        return title.isEmpty() ? bookname.strip() : title;
    }

    /*
     * P4: 저자에서 역할 글자 빼고 ", "로 잇기
     * "지은이: 구병모" → "구병모", "한로로 (HANRORO) (지은이)" → "한로로 (HANRORO)", "홍민정 동화 ;김재희 그림" → "홍민정, 김재희"
     */
    public static String cleanAuthors(String authors) {
        if (authors == null || authors.isBlank()) {
            return null;
        }
        List<String> names = new ArrayList<>();
        for (String part : authors.split("[;,]")) {
            String name = part.strip();
            name = ROLE_PREFIX.matcher(name).replaceFirst("");
            name = ROLE_PAREN.matcher(name).replaceAll("");
            name = ROLE_SUFFIX.matcher(name).replaceFirst("");
            name = name.strip();
            if (!name.isEmpty() && !names.contains(name)) {
                names.add(name);
            }
        }
        return names.isEmpty() ? null : String.join(", ", names);
    }

    /* 빈 글자 → null */
    public static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    /*
     * [6.6 6단계] KDC 이름(class_nm) 정리 (승은 #75 리뷰: 분류 이름이 없는 책은 " > "로 옴)
     * 정보나루는 칸이 비어도 " > " 같은 구분자만 보내요. ">"로 나눠서 빈 조각을 빼고 다시 이어요
     *   "문학 > 한국문학 > 소설" → 그대로 / " > " → null / "문학 >  > " → "문학" / "" → null
     */
    public static String cleanClassName(String value) {
        if (value == null) {
            return null;
        }
        List<String> parts = new ArrayList<>();
        for (String part : value.split(">")) {
            if (!part.isBlank()) {
                parts.add(part.strip());
            }
        }
        return parts.isEmpty() ? null : String.join(" > ", parts);
    }
}
