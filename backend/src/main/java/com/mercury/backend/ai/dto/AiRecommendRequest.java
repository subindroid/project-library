package com.mercury.backend.ai.dto;

import java.util.List;

/*
 * [7.1] API-AI-02 요청 (마법사 1/4~3/4 값. 저장하지 않아서 매번 보냄, API 목록 v2)
 * genreIds 1~3개, keywords = 고른 장르의 칩 중 1~5개 (11/27 3 → 5) → GenreService.checkChoice가 검사
 * gender   FEMALE / MALE / NONE(선택 안 함)
 * ageGroup TEENS / TWENTIES / THIRTIES / FORTIES / FIFTIES_PLUS / NONE
 * gender·ageGroup을 enum 대신 String으로 받는 까닭: 틀린 값이면 JSON 읽기 오류(400 메시지가 다름) 대신
 *   우리 규칙대로 400 INVALID_INPUT + field를 주려고 (AiPickRule.genderLabel·ageLabel에서 검사)
 */
public record AiRecommendRequest(List<Integer> genreIds, List<String> keywords, String gender, String ageGroup) {
}
