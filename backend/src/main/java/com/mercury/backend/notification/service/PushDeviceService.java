package com.mercury.backend.notification.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.external.webpush.EcKeys;
import com.mercury.backend.external.webpush.PushEndpointRule;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.member.service.MemberService;
import com.mercury.backend.notification.domain.PushSubscription;
import com.mercury.backend.notification.dto.PushSubscribeRequest;
import com.mercury.backend.notification.repository.PushSubscriptionRepository;

import lombok.RequiredArgsConstructor;

/*
 * [7.5] 이 기기 웹 푸시 구독 저장·삭제 (API-PUSH-02·03, NOTI-03 ④ "구독 정보는 서버에 저장, 알림 모두 끄기 시 삭제")
 * 탈퇴 때 "그 회원 구독 전부 지우기"는 PushSubscriptionService(6.7부터 있던 것) 그대로
 *   왜 나눴나? PushSubscriptionService는 MeService 테스트 3개가 직접 만들어 써요. 거기에 칸(회원 저장소·시계)을 더하면
 *   그 테스트를 다 고쳐야 해서, 새 일은 새 클래스로 [제안]
 *
 * 종류별 끄기(행사·인기 도서·리뷰)는 여기 말고 PATCH /api/me (member.push_*_enabled, 구독은 남김)
 */
@Service
@RequiredArgsConstructor
public class PushDeviceService {

    static final int USER_AGENT_MAX = 200;    // push_subscription.user_agent VARCHAR(200)

    private final PushSubscriptionRepository pushSubscriptionRepository;
    private final MemberService memberService;          // 회원 표는 member 패키지 service로 (패키지 개편안 1104 2장)
    private final Clock clock;

    /*
     * PUSH-02 이 기기 구독 저장
     * 순서: ① 로그인 (401) ② 값 검사 (400) ③ 같은 endpoint가 있으면 고치고, 없으면 새로
     * 같은 기기에서 두 번 눌러도 줄은 하나 (endpoint UQ) → 화면은 앱을 켤 때마다 불러도 돼요
     */
    @Transactional
    public void subscribe(Long memberId, PushSubscribeRequest request, String userAgent) {
        requireActiveMember(memberId);
        String endpoint = checkEndpoint(request == null ? null : request.endpoint());
        PushSubscribeRequest.Keys keys = request.keys();
        String p256dh = checkKey(keys == null ? null : keys.p256dh(), "keys.p256dh", EcKeys.PUBLIC_KEY_LENGTH, 200);
        String auth = checkKey(keys == null ? null : keys.auth(), "keys.auth", 16, 100);
        if (!EcKeys.isValidPublicKey(EcKeys.decode(p256dh))) {
            throw invalid("keys.p256dh");              // 65바이트지만 곡선 위의 점이 아님
        }
        String agent = cut(userAgent);
        LocalDateTime now = LocalDateTime.now(clock);

        Optional<PushSubscription> existing = pushSubscriptionRepository.findByEndpoint(endpoint);
        if (existing.isPresent()) {
            existing.get().renew(memberId, p256dh, auth, agent, now);   // 바뀐 칸은 트랜잭션 끝에 UPDATE
        } else {
            pushSubscriptionRepository.save(PushSubscription.create(memberId, endpoint, p256dh, auth, agent, now));
        }
    }

    /*
     * PUSH-03 이 기기 구독 삭제 (알림 모두 끄기)
     * 내 구독만 지움. 없거나 남의 것이어도 200 (화면 입장에서는 "이 기기는 이제 안 받음"이면 됨)
     */
    @Transactional
    public void unsubscribe(Long memberId, String endpoint) {
        if (memberId == null) {
            throw new BusinessException(ErrorCode.LOGIN_REQUIRED);
        }
        if (endpoint == null || endpoint.isBlank()) {
            throw invalid("endpoint");
        }
        pushSubscriptionRepository.deleteMine(memberId, endpoint.strip());
    }

    /* 비로그인 또는 탈퇴(다른 기기에서 탈퇴하고 세션만 남음) → 401 */
    private void requireActiveMember(Long memberId) {
        if (memberId == null) {
            throw new BusinessException(ErrorCode.LOGIN_REQUIRED);
        }
        if (memberService.findActive(memberId).isEmpty()) {
            throw new BusinessException(ErrorCode.LOGIN_REQUIRED);
        }
    }

    private static String checkEndpoint(String endpoint) {
        if (!PushEndpointRule.isAllowed(endpoint)) {
            throw invalid("endpoint");
        }
        return endpoint.strip();
    }

    /* base64url 글자인지, 풀면 몇 바이트인지, DB 칸 길이를 넘지 않는지 */
    private static String checkKey(String value, String field, int bytes, int maxChars) {
        if (value == null || value.isBlank() || value.length() > maxChars) {
            throw invalid(field);
        }
        try {
            if (EcKeys.decode(value).length != bytes) {
                throw invalid(field);
            }
        } catch (IllegalArgumentException e) {        // base64url 글자가 아님
            throw invalid(field);
        }
        return value.strip();
    }

    private static String cut(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) {
            return null;
        }
        return userAgent.length() <= USER_AGENT_MAX ? userAgent : userAgent.substring(0, USER_AGENT_MAX);
    }

    private static BusinessException invalid(String field) {
        return new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", field));
    }
}
