package com.mercury.backend.external.kakao;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/*
 * 카카오 사용자 정보 응답 (GET <https://kapi.kakao.com/v2/user/me>) 중 우리가 쓰는 칸만
 * {
 *   "id": 123456789,
 *   "kakao_account": {
 *     "profile": { "nickname": "책읽는사람", "profile_image_url": "https://...", "is_default_image": false }
 *   }
 * }
 * 닉네임·사진 동의를 안 했으면 kakao_account나 profile이 없을 수 있음 → null 검사 필요
 */
@JsonIgnoreProperties(ignoreUnknown = true)
record KakaoUserResponse(Long id, @JsonProperty("kakao_account") Account account) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Account(Profile profile) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Profile(
            String nickname,
            @JsonProperty("profile_image_url") String profileImageUrl,
            @JsonProperty("is_default_image") Boolean defaultImage) {
    }

    /* 카카오 모양 → 우리 모양. 기본 사진(카카오 회색 사람 그림)이면 사진 없음으로 봄 [제안] */
    KakaoProfile toProfile() {
        Profile p = (account == null) ? null : account.profile();
        String nickname = (p == null) ? null : p.nickname();
        String imageUrl = (p == null || Boolean.TRUE.equals(p.defaultImage())) ? null : p.profileImageUrl();
        return new KakaoProfile(String.valueOf(id), nickname, imageUrl);
    }
}