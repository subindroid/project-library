package com.mercury.backend.readinglog.service;

import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.readinglog.domain.ForbiddenWord;
import com.mercury.backend.readinglog.repository.ForbiddenWordRepository;

import lombok.RequiredArgsConstructor;

/*
 * 금칙어 검사 (닉네임 5.5, 리뷰 BOOK-05가 같이 씀)
 * 규칙 (순서 가이드 5장): 공백을 빼고 영어는 소문자로 바꾼 뒤, 금칙어가 "들어 있으면" 걸림
 *   예) "관 리 자" → "관리자" → 걸림 / "ADMIN123" → "admin123" → admin 들어 있음 → 걸림
 * 금칙어는 몇십 개라 부를 때마다 DB에서 다 읽음 (나중에 많아지면 캐시)
 */
@Component
@RequiredArgsConstructor
public class ForbiddenWordChecker {

    private final ForbiddenWordRepository forbiddenWordRepository;

    @Transactional(readOnly = true)
    public boolean containsForbiddenWord(String text) {
        List<String> words = forbiddenWordRepository.findAll().stream()
                .map(ForbiddenWord::getWord)
                .toList();
        return containsAny(text, words);
    }

    /* 실제 비교. 테스트와 닉네임 사칭 방지(NicknameService)에서 DB 없이 부르려고 public static */
    public static boolean containsAny(String text, List<String> words) {
        String target = normalize(text);
        for (String word : words) {
            String w = normalize(word);
            if (!w.isEmpty() && target.contains(w)) {
                return true;
            }
        }
        return false;
    }

    /* 공백 전부 빼고 소문자로 */
    public static String normalize(String text) {
        return text.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
    }
}