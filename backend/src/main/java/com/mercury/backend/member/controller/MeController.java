package com.mercury.backend.member.controller;

import java.time.Clock;
import java.time.LocalDateTime;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.mercury.backend.auth.service.ReauthSession;
import com.mercury.backend.auth.service.SessionLoginService;
import com.mercury.backend.global.common.ApiResponse;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.member.dto.MeResponse;
import com.mercury.backend.member.dto.MeUpdateRequest;
import com.mercury.backend.member.service.MeService;
import com.mercury.backend.readinglog.service.ReadingLogQueryService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;

/*
 * 내 정보 API (API-ME)
 * [6.6] 내 서재 요약(library)은 여기서 readinglog에 물어봐서 붙여요
 *   왜 MeService가 아니라 컨트롤러? readinglog 서비스는 이미 member를 써요(리뷰 쓴 사람 이름·프로필).
 *   MeService까지 readinglog를 부르면 서비스끼리 서로를 부르게 돼요. 그래서 서비스는 한 방향만 두고,
 *   응답을 합치는 일은 컨트롤러가 해요 (6.3 LibraryController가 예정 행사를 붙인 것과 같은 방식)
 * [6.7] 본인 확인 검사(ReauthSession)도 컨트롤러에서 해요. 같은 이유: auth는 이미 member를 써서,
 *   MeService가 auth를 부르면 서로 부르게 돼요. ReauthSession은 세션만 보는 작은 도구라 컨트롤러가 쓰기 좋아요
 */
@RestController
@RequiredArgsConstructor
public class MeController {

    private final MeService meService;
    private final ReadingLogQueryService readingLogQueryService;
    private final Clock clock;   // [6.7] 본인 확인 유효 시간 계산용
    private final SessionLoginService sessionLoginService;   // [6.7] 탈퇴 뒤 세션 끊기 (로그아웃과 같은 일)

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
        return ApiResponse.ok(withLibrary(me, memberId));
    }

    /*
     * [6.7] API-ME-02 PATCH /api/me 내 정보 수정 (보낸 칸만)
     * 순서: ① 로그인 (401) ② 프로필 칸이 있으면 10분 안 본인 확인 (403) ③ 값 검사·저장 (400·409)
     * 응답은 ME-01과 같은 모양 (화면이 받은 값으로 바로 갱신)
     */
    @PatchMapping("/api/me")
    public ApiResponse<MeResponse> update(@AuthenticationPrincipal Long memberId,
            @RequestBody MeUpdateRequest request, HttpSession session) {
        if (memberId == null) {
            throw new BusinessException(ErrorCode.LOGIN_REQUIRED);   // 비로그인에게 "본인 확인하세요"가 먼저 가지 않게
        }
        if (request.touchesProfile()) {
            ReauthSession.require(session, memberId, LocalDateTime.now(clock), ReauthSession.FOR_EDIT);
        }
        return ApiResponse.ok(withLibrary(meService.update(memberId, request), memberId));
    }

    /*
     * [6.7] API-ME-03 DELETE /api/me 탈퇴
     * 순서: ① 로그인 (401) ② 5분 안 본인 확인 (403) ③ 탈퇴 처리 (한 트랜잭션) ④ 세션 끊기 → 200, data null
     * ④를 ③ 뒤에 두는 이유: ③이 실패하면 로그인은 그대로 남아야 다시 시도할 수 있어서
     * 배포 서버(Spring Session JDBC)는 invalidate 때 SPRING_SESSION 행도 같이 지워져요 (API v2 ME-03 [11/12])
     */
    @DeleteMapping("/api/me")
    public ApiResponse<Void> withdraw(@AuthenticationPrincipal Long memberId, HttpServletRequest request) {
        if (memberId == null) {
            throw new BusinessException(ErrorCode.LOGIN_REQUIRED);
        }
        ReauthSession.require(request.getSession(false), memberId, LocalDateTime.now(clock), ReauthSession.FOR_WITHDRAW);
        meService.withdraw(memberId);
        sessionLoginService.logout(request);
        return ApiResponse.ok(null);
    }

    private MeResponse withLibrary(MeResponse me, Long memberId) {
        return me.withLibrary(readingLogQueryService.librarySummary(memberId));
    }
}
