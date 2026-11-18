package com.mercury.backend.external.kakao;

/*
 * 카카오에서 받아 우리 쪽(auth)으로 넘기는 값 3개
 * 카카오 칸 이름(kakao_account 등)은 external/kakao 안에서만 쓰고, 밖으로는 이 모양으로만 내보냄 (작업지침)
 *
 * kakaoId         카카오 회원번호 → member.provider_id (숫자지만 칸이 VARCHAR(50)이라 글자로)
 * nickname        카카오 닉네임 (동의 안 했으면 null) → S7에 미리 채우기만, 그대로 쓰지 않음
 * profileImageUrl 카카오 프로필 사진 주소 https (동의 안 했거나 기본 사진이면 null)
 */
public record KakaoProfile(String kakaoId, String nickname, String profileImageUrl) {
}