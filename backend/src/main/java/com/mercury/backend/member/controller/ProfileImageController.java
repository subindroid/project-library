package com.mercury.backend.member.controller;

import java.time.Clock;
import java.time.LocalDateTime;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.mercury.backend.auth.service.ReauthSession;
import com.mercury.backend.global.common.ApiResponse;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.member.dto.ProfileImageResponse;
import com.mercury.backend.member.service.ProfileImageService;

import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;

/*
 * [6.7 사진] 내 사진 올리기·지우기 (API-ME-04·05). 둘 다 회원 + 본인 확인 10분 (API v2 ME-02 11/4 확정)
 * MeController와 나눈 이유: 파일을 받는 주소라 모양이 달라서 + 가이드 ①과 파일이 덜 겹치게
 */
@RestController
@RequiredArgsConstructor
public class ProfileImageController {

    private final ProfileImageService profileImageService;
    private final Clock clock;

    /*
     * API-ME-04 POST /api/me/profile-image (multipart/form-data, 파일 칸 이름 "file")
     * required = false: 파일 칸이 없거나 multipart가 아니면 스프링 오류(500) 대신 IMAGE_INVALID로 가게
     */
    @PostMapping("/api/me/profile-image")
    public ApiResponse<ProfileImageResponse> upload(@AuthenticationPrincipal Long memberId,
            @RequestParam(value = "file", required = false) MultipartFile file, HttpSession session) {
        checkLoginAndReauth(memberId, session);
        return ApiResponse.ok(new ProfileImageResponse(profileImageService.upload(memberId, file)));
    }

    /* API-ME-05 DELETE /api/me/profile-image → 호롱이로 */
    @DeleteMapping("/api/me/profile-image")
    public ApiResponse<ProfileImageResponse> remove(@AuthenticationPrincipal Long memberId, HttpSession session) {
        checkLoginAndReauth(memberId, session);
        return ApiResponse.ok(new ProfileImageResponse(profileImageService.remove(memberId)));
    }

    /* ① 로그인 (401) ② 10분 안 본인 확인 (403) — MeController.update와 같은 순서 */
    private void checkLoginAndReauth(Long memberId, HttpSession session) {
        if (memberId == null) {
            throw new BusinessException(ErrorCode.LOGIN_REQUIRED);
        }
        ReauthSession.require(session, memberId, LocalDateTime.now(clock), ReauthSession.FOR_EDIT);
    }
}
