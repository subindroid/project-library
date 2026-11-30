package com.mercury.backend.external.webpush;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.Signature;
import java.time.Instant;

/*
 * [7.5] VAPID 서명 (RFC 8292). 푸시 서버에 "이 알림은 그 공개키 주인(우리 서버)이 보낸 것"이라고 증명
 *
 * JWT = 머리.내용.서명 (세 덩어리를 점으로 이음, 각각 base64url)
 *   머리 {"typ":"JWT","alg":"ES256"}
 *   내용 {"aud":"https://fcm.googleapis.com","exp":지금+12시간,"sub":"mailto:..."}
 *        aud = 보낼 푸시 서버 주소의 앞부분(https://이름). 다른 푸시 서버에 이 서명을 재사용 못 하게
 *        exp = 서명이 끝나는 시각(초). 푸시 서버는 24시간보다 먼 값을 거절해서 12시간
 *   서명 = VAPID 개인키로 ES256 (r 32바이트 + s 32바이트)
 * 요청 헤더: Authorization: vapid t=<JWT>, k=<VAPID 공개키>
 */
public final class VapidJwt {

    static final long EXPIRES_SECONDS = 12 * 60 * 60;

    private VapidJwt() {
    }

    /* 보낼 주소 → "https://fcm.googleapis.com" (포트가 있으면 포트까지) */
    static String audience(String endpoint) {
        URI uri = URI.create(endpoint);
        String port = uri.getPort() == -1 ? "" : ":" + uri.getPort();
        return uri.getScheme() + "://" + uri.getHost() + port;
    }

    /* Authorization 헤더 값 하나 만들기 */
    static String authorization(VapidKeys keys, String endpoint, Instant now) {
        String header = b64("{\"typ\":\"JWT\",\"alg\":\"ES256\"}");
        String claims = b64("{\"aud\":\"" + audience(endpoint) + "\",\"exp\":" + (now.getEpochSecond() + EXPIRES_SECONDS)
                + ",\"sub\":\"" + keys.subject() + "\"}");
        String signingInput = header + "." + claims;
        try {
            // P1363 = 서명을 r||s 64바이트로 (JWT 규칙). 그냥 SHA256withECDSA는 다른 모양(DER)이라 푸시 서버가 거절
            Signature signer = Signature.getInstance("SHA256withECDSAinP1363Format");
            signer.initSign(keys.privateKey());
            signer.update(signingInput.getBytes(StandardCharsets.US_ASCII));
            String jwt = signingInput + "." + EcKeys.encode(signer.sign());
            return "vapid t=" + jwt + ", k=" + keys.publicKeyText();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("VAPID 서명 실패", e);
        }
    }

    private static String b64(String json) {
        return EcKeys.encode(json.getBytes(StandardCharsets.UTF_8));
    }
}
