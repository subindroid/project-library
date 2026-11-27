package com.mercury.backend.auth.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

/* [6.7] 카카오 본인 확인 표시: 한 번 꺼내면 지워져야 다음 보통 로그인이 본인 확인으로 잘못 처리되지 않아요 */
class KakaoReauthSessionTest {

    @Test
    void 표시하면_한_번만_꺼낼_수_있다() {
        MockHttpSession session = new MockHttpSession();
        KakaoSession.markReauth(session);

        assertThat(KakaoSession.takeReauth(session)).isTrue();
        assertThat(KakaoSession.takeReauth(session)).isFalse();
    }

    @Test
    void 표시가_없으면_false() {
        assertThat(KakaoSession.takeReauth(new MockHttpSession())).isFalse();
    }
}
