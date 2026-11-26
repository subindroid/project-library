package com.mercury.backend.genre.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

/*
 * [7.1] seed 06_genre.sql 점검 (DB 없이 파일 글자만 읽음, 5.5 ForbiddenWordSeedTest와 같은 생각)
 * 승은과 칩 글자를 바꾼 뒤에도 이 테스트로: 칩 30자 이하, 같은 장르에 같은 칩 두 번 없음(UQ), 장르마다 칩 3개 이상
 */
class GenreSeedTest {

    private static final Path SEED = Path.of("src/main/resources/db/seed/06_genre.sql");
    private static final Pattern GENRE = Pattern.compile("\\((\\d+), '([^']+)', \\d+, NOW\\(\\), NULL\\)");
    private static final Pattern CHIP = Pattern.compile("\\((\\d+), '([^']+)', \\d+, NOW\\(\\), NULL\\)");

    @Test
    void 장르와_칩이_규칙에_맞다() throws IOException {
        String sql = Files.readString(SEED, StandardCharsets.UTF_8);
        int split = sql.indexOf("INSERT INTO genre_keyword");
        Map<Integer, String> genres = new HashMap<>();
        Matcher g = GENRE.matcher(sql.substring(0, split));
        while (g.find()) {
            genres.put(Integer.parseInt(g.group(1)), g.group(2));
        }
        Map<Integer, List<String>> chips = new HashMap<>();
        Matcher c = CHIP.matcher(sql.substring(split));
        while (c.find()) {
            chips.computeIfAbsent(Integer.parseInt(c.group(1)), k -> new ArrayList<>()).add(c.group(2));
        }

        assertThat(genres).hasSize(12);
        assertThat(new HashSet<>(genres.values())).hasSize(12);              // 장르 이름 UQ
        assertThat(genres.values()).allMatch(name -> name.length() <= 20);   // genre.name VARCHAR(20)
        assertThat(chips.keySet()).isEqualTo(genres.keySet());              // 칩 없는 장르 없음, 없는 장르 번호 없음
        for (List<String> list : chips.values()) {
            assertThat(list).hasSizeGreaterThanOrEqualTo(3);
            assertThat(Set.copyOf(list)).hasSameSizeAs(list);                // UQ(genre_id, keyword)
            assertThat(list).allMatch(k -> k.length() <= 30 && !k.isBlank());
        }
    }
}
