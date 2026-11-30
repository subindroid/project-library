package com.mercury.backend.notification.controller;

import org.springframework.http.HttpHeaders;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import com.mercury.backend.external.webpush.VapidKeys;
import com.mercury.backend.global.common.ApiResponse;
import com.mercury.backend.notification.dto.PushPublicKeyResponse;
import com.mercury.backend.notification.dto.PushSubscribeRequest;
import com.mercury.backend.notification.dto.PushUnsubscribeRequest;
import com.mercury.backend.notification.service.PushDeviceService;

import lombok.RequiredArgsConstructor;

/*
 * [7.5] 웹 푸시 구독 API (API-PUSH-01~03, NOTI-03, 화면 S15)
 * SecurityConfig는 /api/me/** 를 막지 않아서(anyRequest permitAll) 로그인 검사는 서비스가 해요 (FavoriteController와 같음)
 */
@RestController
@RequiredArgsConstructor
public class PushController {

    private final VapidKeys vapidKeys;
    private final PushDeviceService pushDeviceService;

    /* API-PUSH-01 GET /api/push/public-key (누구나) */
    @GetMapping("/api/push/public-key")
    public ApiResponse<PushPublicKeyResponse> publicKey() {
        return ApiResponse.ok(new PushPublicKeyResponse(vapidKeys.isEnabled(), vapidKeys.publicKeyText()));
    }

    /*
     * API-PUSH-02 POST /api/me/push-subscriptions (회원) → 200, data null
     * User-Agent 헤더 = 브라우저가 알아서 붙이는 "어떤 기기·브라우저" 글자. 화면이 따로 안 보내도 됨
     */
    @PostMapping("/api/me/push-subscriptions")
    public ApiResponse<Void> subscribe(@AuthenticationPrincipal Long memberId,
            @RequestBody PushSubscribeRequest request,
            @RequestHeader(value = HttpHeaders.USER_AGENT, required = false) String userAgent) {
        pushDeviceService.subscribe(memberId, request, userAgent);
        return ApiResponse.ok(null);
    }

    /* API-PUSH-03 DELETE /api/me/push-subscriptions (회원) { "endpoint": "..." } → 200, data null */
    @DeleteMapping("/api/me/push-subscriptions")
    public ApiResponse<Void> unsubscribe(@AuthenticationPrincipal Long memberId,
            @RequestBody PushUnsubscribeRequest request) {
        pushDeviceService.unsubscribe(memberId, request == null ? null : request.endpoint());
        return ApiResponse.ok(null);
    }
}
