package com.mercury.backend.genre.dto;

import java.util.List;

/*
 * [7.1] AI 추천(AI-02)이 받은 장르·키워드를 검사한 결과 (ai 패키지가 genre 표를 직접 안 읽게, 패키지 개편안 규칙)
 * chosenGenres = 고른 장르 이름 (고른 순서 그대로) 예) ["소설", "과학"]
 * keywords     = 고른 칩 글자 (검사 통과한 것만, 고른 순서 그대로)
 * allGenres    = 전체 장르 이름 (AI에게 "genre 칸은 이 중 하나만 써" 할 때)
 */
public record GenreChoice(List<String> chosenGenres, List<String> keywords, List<String> allGenres) {
}