package com.mercury.backend.external.webpush;

import java.net.URI;
import java.util.List;
import java.util.Locale;

/*
 * [7.5] 구독 주소(endpoint)가 진짜 브라우저 푸시 서버인지 [제안]
 *
 * 왜? 서버는 이 주소로 POST를 보내요. 아무 주소나 받아 주면 나쁜 사용자가 "우리 서버 안쪽 주소"를 넣어
 *     서버가 거기에 요청을 보내게 만들 수 있어요 (SSRF라고 부르는 공격). 그래서 알려진 푸시 서버만 받아요
 * 브라우저별 푸시 서버 (2026-11 기준)
 *   크롬·삼성 인터넷·안드로이드 = fcm.googleapis.com
 *   파이어폭스                  = updates.push.services.mozilla.com
 *   엣지                        = *.notify.windows.com
 *   사파리·아이폰               = web.push.apple.com
 * 새 브라우저가 다른 주소를 쓰면 여기에 한 줄 더하기
 */
public final class PushEndpointRule {

    static final int MAX_LENGTH = 500;   // push_subscription.endpoint VARCHAR(500)

    // 이 이름이거나, 이 이름으로 끝나는 주소(앞에 점)만 허용
    static final List<String> ALLOWED_HOSTS = List.of(
            "fcm.googleapis.com",
            "push.services.mozilla.com",
            "notify.windows.com",
            "push.apple.com");

    private PushEndpointRule() {
    }

    public static boolean isAllowed(String endpoint) {
        if (endpoint == null || endpoint.isBlank() || endpoint.length() > MAX_LENGTH) {
            return false;
        }
        URI uri;
        try {
            uri = URI.create(endpoint.strip());
        } catch (IllegalArgumentException e) {
            return false;
        }
        if (!"https".equals(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null) {
            return false;                       // https만, 아이디:비번@ 들어간 주소는 거절
        }
        if (uri.getPort() != -1 && uri.getPort() != 443) {
            return false;
        }
        String host = uri.getHost().toLowerCase(Locale.ROOT);
        for (String allowed : ALLOWED_HOSTS) {
            if (host.equals(allowed) || host.endsWith("." + allowed)) {
                return true;
            }
        }
        return false;
    }
}
