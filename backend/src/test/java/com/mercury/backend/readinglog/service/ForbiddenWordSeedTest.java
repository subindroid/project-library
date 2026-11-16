package com.mercury.backend.readinglog.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/*
 * 금칙어 seed(05_forbidden_word.sql)를 직접 읽어서
 *   - 정상 닉네임·리뷰 문장이 하나도 안 막히는지
 *   - 막아야 할 표현은 막히는지
 * 확인 (11/13 팀 결정: 부분 일치라서 정상 단어가 막히는 걸 테스트로 지킴)
 * seed에 단어를 더하면 이 테스트부터 돌려 보기. 정상 문장이 막히면 그 단어를 다시 생각하기
 */
class ForbiddenWordSeedTest {

    private static final Path SEED = Path.of("src/main/resources/db/seed/05_forbidden_word.sql");
    private static List<String> words;

    @BeforeAll
    static void readSeed() throws IOException {
        String sql = Files.readString(SEED, StandardCharsets.UTF_8);
        Matcher m = Pattern.compile("\\('([^']+)',\\s*NOW\\(\\)").matcher(sql);   // ('씨발', NOW(), NULL) 에서 '씨발'
        words = m.results().map(r -> r.group(1)).toList();
    }

    @Test
    void seed에서_단어를_읽었다() {
        assertThat(words).hasSizeGreaterThan(30).contains("씨발", "병신", "fuck");
    }

    @Test
    void 한_글자짜리는_좆_썅만() {
        // 한 글자는 정상 단어에 섞이기 쉬워서, 다른 뜻이 없는 것만 남김
        assertThat(words.stream().filter(w -> w.length() == 1).toList()).containsExactlyInAnyOrder("좆", "썅");
    }

    @Test
    void 정상_닉네임과_문장은_안_막힌다() {
        List<String> normal = List.of(
                "책읽는호롱이", "도서관지기", "새끼 고양이", "시발점", "정사각형", "유방암 예방 도서",
                "2025년 독서", "청소년문학", "5개년 계획", "등신대", "닥쳐올 위기", "불이 꺼져 있었다",
                "보지 마세요", "엿보기", "미친듯이 읽음", "셀카여행", "성인독서모임", "섹션장", "구멍가게",
                "동거인", "culture", "mentor", "Essex", "sexton", "badminton", "애자일", "개나리", "개구리",
                "개발자", "씨앗", "수박씨", "신발", "십자가", "병원", "지구", "존재", "미친 존재감",
                "도서관 관리자 인터뷰", "운영자 인터뷰가 실린 책", "병아리", "시바견", "쌍둥이");
        for (String text : normal) {
            assertThat(ForbiddenWordChecker.containsAny(text, words))
                    .as("정상인데 막힘: " + text)
                    .isFalse();
        }
    }

    @Test
    void 욕설과_변형은_막힌다() {
        List<String> bad = List.of(
                "씨발", "씨 발", "ㅅㅂ", "병신같은", "개새끼야", "좆같네", "존나 재밌음", "FUCK", "tlqkf", "한남충");
        for (String text : bad) {
            assertThat(ForbiddenWordChecker.containsAny(text, words))
                    .as("막아야 하는데 통과: " + text)
                    .isTrue();
        }
    }
}