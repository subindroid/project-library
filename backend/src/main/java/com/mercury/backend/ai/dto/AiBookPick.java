package com.mercury.backend.ai.dto;

/*
 * [7.1] AI가 고른 책 한 권 (AI가 준 그대로. 아직 진짜 있는 책인지 모름)
 * ISBN은 받지 않아요 (AI-05 ③: AI는 ISBN을 자주 지어내서). ISBN은 카카오 확인에서 붙여요
 * genre = 우리 장르 이름 중 하나 (JSON 모양에서 enum으로 막아 둠), reason = 1~2문장 이유
 */
public record AiBookPick(String title, String author, String genre, String reason) {
}
