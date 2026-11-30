package com.mercury.backend.external.webpush;

import java.net.URI;
import java.time.Clock;
import java.time.Duration;

import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import lombok.extern.slf4j.Slf4j;

/*
 * [7.5] 진짜 웹 푸시 보내기: 구독 주소(endpoint)로 암호화한 몸통을 POST
 *
 *   POST https://fcm.googleapis.com/fcm/send/...
 *   Authorization: vapid t=<서명>, k=<VAPID 공개키>   (VapidJwt)
 *   Content-Encoding: aes128gcm                        (WebPushCrypto로 잠갔다)
 *   Content-Type: application/octet-stream
 *   TTL: 86400                                         (폰이 꺼져 있으면 최대 하루 기다림)
 *   Urgency: normal
 *   몸통: 잠근 바이트
 * 응답 201 = 받음. 404, 410 = 구독 끝남. 나머지 = 실패
 *
 * 로그에는 주소 전체를 안 찍고 푸시 서버 이름만 (주소 자체가 그 기기의 비밀 번호 같은 것이라)
 * 서버 -> 푸시 서버는 밖으로 나가는 443이라 KT 방화벽에서 이미 열려 있음. 받는 쪽(80/443)과는 상관없음
 */
@Slf4j
@Component
public class HttpWebPushClient implements WebPushClient {

    private final VapidKeys vapidKeys;
    private final Clock clock;
    private final RestClient restClient;

    public HttpWebPushClient(VapidKeys vapidKeys, Clock clock) {
        this.vapidKeys = vapidKeys;
        this.clock = clock;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(10));
        this.restClient = RestClient.builder().requestFactory(factory).build();
    }

    @Override
    public boolean isEnabled() {
        return vapidKeys.isEnabled();
    }

    @Override
    public WebPushResult send(WebPushTarget target, byte[] payload, int ttlSeconds) {
        if (!vapidKeys.isEnabled()) {
            return WebPushResult.FAILED;
        }
        String host = hostOf(target.endpoint());
        byte[] body;
        try {
            body = WebPushCrypto.encrypt(payload, EcKeys.decode(target.p256dh()), EcKeys.decode(target.auth()));
        } catch (RuntimeException e) {
            log.warn("웹 푸시 암호화 실패({}): {}", host, e.getClass().getSimpleName());   // 키가 이상한 구독
            return WebPushResult.FAILED;
        }
        try {
            // exchange = 상태 코드를 직접 봄 (retrieve는 4xx·5xx면 예외를 던져서 410을 구분하기 번거로움)
            int status = restClient.post()
                    .uri(URI.create(target.endpoint()))
                    .header("Authorization", VapidJwt.authorization(vapidKeys, target.endpoint(), clock.instant()))
                    .header("Content-Encoding", "aes128gcm")
                    .header("TTL", String.valueOf(ttlSeconds))
                    .header("Urgency", "normal")
                    .contentType(MediaType.APPLICATION_OCTET_STREAM)
                    .body(body)
                    .exchange((request, response) -> response.getStatusCode().value());
            if (status >= 200 && status < 300) {
                return WebPushResult.SENT;
            }
            if (status == 404 || status == 410) {
                return WebPushResult.GONE;
            }
            log.warn("웹 푸시 실패({}): HTTP {}", host, status);
            return WebPushResult.FAILED;
        } catch (RestClientException e) {
            log.warn("웹 푸시 연결 실패({}): {}", host, e.getClass().getSimpleName());
            return WebPushResult.FAILED;
        }
    }

    private static String hostOf(String endpoint) {
        try {
            return URI.create(endpoint).getHost();
        } catch (IllegalArgumentException e) {
            return "?";
        }
    }
}
