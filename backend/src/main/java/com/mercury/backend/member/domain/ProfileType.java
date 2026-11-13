package com.mercury.backend.member.domain;

/* member.profile_type: 프로필 모양 */
public enum ProfileType {
    HORONGI,  // 호롱이 + 배경색 (기본)
    NONE,     // 호롱이 없이 배경색만
    PHOTO,    // 내가 올린 사진 (Moderation 통과)
    KAKAO     // 카카오 프로필 사진
}