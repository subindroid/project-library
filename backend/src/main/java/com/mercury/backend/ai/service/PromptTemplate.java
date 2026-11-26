package com.mercury.backend.ai.service;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/*
 * [7.1] 프롬프트 글 파일 (src/main/resources/ai/*.txt) 읽기 + {{이름}} 칸 채우기
 * 프롬프트 글은 승은 몫 → 자바 코드를 몰라도 txt만 고치면 돼요 (고친 뒤 서버 다시 시작)
 * 7.2 말로 검색·7.3 AI 책찾기도 같은 방법으로 쓸 수 있어요
 */
public final class PromptTemplate {

    private static final Pattern SLOT = Pattern.compile("\\{\\{([A-Z_]+)}}");   // {{ASK_COUNT}} 같은 칸

    private PromptTemplate() {
    }

    /* classpath 파일 → 글자. 없으면 서버 쪽 실수라 IllegalStateException (화면에는 500) */
    public static String load(String path) {
        try (InputStream in = PromptTemplate.class.getClassLoader().getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("프롬프트 파일이 없어요: " + path);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).strip();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /*
     * {{이름}} → values의 값. 파일에 있는데 values에 없는 칸이 하나라도 있으면 IllegalStateException
     * (승은이 txt에 새 칸을 적었는데 코드가 안 채우면 AI에게 "{{MOOD}}" 글자가 그대로 가는 걸 막음)
     */
    public static String fill(String template, Map<String, String> values) {
        Matcher m = SLOT.matcher(template);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            String value = values.get(m.group(1));
            if (value == null) {
                throw new IllegalStateException("프롬프트 칸을 못 채웠어요: {{" + m.group(1) + "}}");
            }
            m.appendReplacement(out, Matcher.quoteReplacement(value));   // 값에 $ \ 가 있어도 그대로
        }
        m.appendTail(out);
        return out.toString();
    }
}
