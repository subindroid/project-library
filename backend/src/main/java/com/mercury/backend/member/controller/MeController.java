package com.mercury.backend.member.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mercury.backend.global.common.ApiResponse;
import com.mercury.backend.member.dto.MeResponse;
import com.mercury.backend.member.service.MeService;
import com.mercury.backend.readinglog.service.ReadingLogQueryService;

import lombok.RequiredArgsConstructor;

/*
 * 내 정보 API (API-ME)
 * [6.6] 내 서재 요약(library)은 여기서 readinglog에 물어봐서 붙여요
 *   왜 MeService가 아니라 컨트롤러? readinglog 서비스는 이미 member를 써요(리뷰 쓴 사람 이름·프로필).
 *   MeService까지 readinglog를 부르면 서비스끼리 서로를 부르게 돼요. 그래서 서비스는 한 방향만 두고,
 *   응답을 합치는 일은 컨트롤러가 해요 (6.3 LibraryController가 예정 행사를 붙인 것과 같은 방식)
 */
@RestController
@RequiredArgsConstructor
public class MeController {

    private final MeService meService;
    private final ReadingLogQueryService readingLogQueryService;

    /*
     * API-ME-01 GET /api/me
     * @AuthenticationPrincipal: 세션에 저장한 표의 주인(회원 번호)을 꺼내 줌. 비로그인이면 null
     */
    @GetMapping("/api/me")
    public ApiResponse<MeResponse> me(@AuthenticationPrincipal Long memberId) {
        MeResponse me = meService.getMe(memberId);
        if (me == null) {
            return ApiResponse.ok(null);          // 비로그인: data null (11/4 확정)
        }
        return ApiResponse.ok(me.withLibrary(readingLogQueryService.librarySummary(memberId)));
    }
}