package com.mercury.backend.external.webpush;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/* [7.5] 2단계: 구독 주소는 알려진 푸시 서버(https)만 (SSRF 막기) */
class PushEndpointRuleTest {

    @Test
    void 브라우저_푸시_서버는_통과() {
        assertThat(PushEndpointRule.isAllowed("https://fcm.googleapis.com/fcm/send/abc:APA91b")).isTrue();
        assertThat(PushEndpointRule.isAllowed("https://updates.push.services.mozilla.com/wpush/v2/gAAA")).isTrue();
        assertThat(PushEndpointRule.isAllowed("https://wns2-pn1p.notify.windows.com/w/?token=AwYAAA")).isTrue();
        assertThat(PushEndpointRule.isAllowed("https://web.push.apple.com/QGuQyavXutnMH")).isTrue();
    }

    @Test
    void http나_다른_주소는_거절() {
        assertThat(PushEndpointRule.isAllowed("http://fcm.googleapis.com/fcm/send/abc")).isFalse();     // https 아님
        assertThat(PushEndpointRule.isAllowed("https://localhost:8080/api/admin")).isFalse();          // 우리 서버 안쪽
        assertThat(PushEndpointRule.isAllowed("https://169.254.169.254/latest")).isFalse();
        assertThat(PushEndpointRule.isAllowed("https://evilfcm.googleapis.com.attacker.kr/x")).isFalse(); // 이름 끝이 다름
        assertThat(PushEndpointRule.isAllowed("https://notfcm.googleapis.com/x")).isFalse();            // 점 없이 붙은 이름
        assertThat(PushEndpointRule.isAllowed("https://fcm.googleapis.com:8443/x")).isFalse();          // 다른 포트
        assertThat(PushEndpointRule.isAllowed("https://user:pw@fcm.googleapis.com/x")).isFalse();
    }

    @Test
    void 비었거나_너무_길면_거절() {
        assertThat(PushEndpointRule.isAllowed(null)).isFalse();
        assertThat(PushEndpointRule.isAllowed(" ")).isFalse();
        assertThat(PushEndpointRule.isAllowed("https://fcm.googleapis.com/" + "a".repeat(480))).isFalse();  // 500자 넘음
        assertThat(PushEndpointRule.isAllowed("https://fcm.googleapis.com/ 띄어쓰기")).isFalse();             // 주소 모양 아님
    }
}
