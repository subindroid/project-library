package com.mercury.backend.member.dto;

/*
 * [6.7 사진] API-ME-04·05 응답: { "profile": { "type": "PHOTO", "color": null, "imageUrl": "/uploads/profile/1024_….jpg" } }
 * profile 모양은 /api/me의 profile과 같아요 (MeResponse.Profile을 그대로 씀)
 */
public record ProfileImageResponse(MeResponse.Profile profile) {
}
