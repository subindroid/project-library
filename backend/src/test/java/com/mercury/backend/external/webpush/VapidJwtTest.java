package com.mercury.backend.external.webpush;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.Signature;
import java.time.Instant;

import org.junit.jupiter.api.Test;

/* [7.5] 3단계: VAPID 서명 헤더 모양과 서명이 맞는지 */
class VapidJwtTest {

    private static final Instant NOW = Instant.parse("2026-12-01T00:00:00Z");

    @Test
    void aud는_푸시_서버_주소_앞부분만() {
        assertThat(VapidJwt.audience("https://fcm.googleapis.com/fcm/send/abc")).isEqualTo("https://fcm.googleapis.com");
        assertThat(VapidJwt.audience("https://web.push.apple.com/QGu")).isEqualTo("https://web.push.apple.com");
        assertThat(VapidJwt.audience("http://127.0.0.1:8099/push/1")).isEqualTo("http://127.0.0.1:8099");
    }

    @Test
    void 헤더는_vapid_t와_k이고_공개키로_서명이_확인된다() throws Exception {
        KeyPair pair = TestKeys.newPair();
        VapidKeys keys = new VapidKeys(TestKeys.publicText(pair), TestKeys.privateText(pair), "mailto:no-reply@seoro-library.kr");

        String header = VapidJwt.authorization(keys, "https://fcm.googleapis.com/fcm/send/abc", NOW);

        assertThat(header).startsWith("vapid t=").endsWith(", k=" + TestKeys.publicText(pair));
        String jwt = header.substring("vapid t=".length(), header.indexOf(", k="));
        String[] parts = jwt.split("\\.");
        assertThat(parts).hasSize(3);

        String head = new String(EcKeys.decode(parts[0]), StandardCharsets.UTF_8);
        String claims = new String(EcKeys.decode(parts[1]), StandardCharsets.UTF_8);
        assertThat(head).isEqualTo("{\"typ\":\"JWT\",\"alg\":\"ES256\"}");
        assertThat(claims).isEqualTo("{\"aud\":\"https://fcm.googleapis.com\",\"exp\":" + (NOW.getEpochSecond() + 43200)
                + ",\"sub\":\"mailto:no-reply@seoro-library.kr\"}");

        byte[] sig = EcKeys.decode(parts[2]);
        assertThat(sig).hasSize(64);                   // r 32 + s 32 (JWT ES256 모양)
        Signature v = Signature.getInstance("SHA256withECDSAinP1363Format");
        v.initVerify(pair.getPublic());
        v.update((parts[0] + "." + parts[1]).getBytes(StandardCharsets.US_ASCII));
        assertThat(v.verify(sig)).isTrue();
    }
}
