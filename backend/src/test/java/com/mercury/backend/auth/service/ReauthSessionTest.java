package com.mercury.backend.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectOutputStream;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;

/* [6.7] 본인 확인 표시 (세션). MockHttpSession = 테스트용 가짜 세션 */
class ReauthSessionTest {

    private static final LocalDateTime AT = LocalDateTime.of(2026, 11, 27, 14, 0);
    private static final Long ME = 7L;

    @Test
    void 확인하고_10분_안이면_수정_가능() {
        MockHttpSession session = new MockHttpSession();
        ReauthSession.mark(session, ME, AT);

        assertThat(ReauthSession.isValid(session, ME, AT.plusMinutes(9).plusSeconds(59), ReauthSession.FOR_EDIT)).isTrue();
        assertThat(ReauthSession.isValid(session, ME, AT.plusMinutes(10), ReauthSession.FOR_EDIT)).isFalse(); // 딱 10분 = 지남
    }

    @Test
    void 탈퇴는_5분() {
        MockHttpSession session = new MockHttpSession();
        ReauthSession.mark(session, ME, AT);

        assertThat(ReauthSession.isValid(session, ME, AT.plusMinutes(4), ReauthSession.FOR_WITHDRAW)).isTrue();
        assertThat(ReauthSession.isValid(session, ME, AT.plusMinutes(6), ReauthSession.FOR_WITHDRAW)).isFalse();
    }

    @Test
    void 다른_회원이_해_둔_확인은_안_됨() {
        MockHttpSession session = new MockHttpSession();
        ReauthSession.mark(session, 8L, AT);   // 같은 브라우저에서 8번이 확인하고 → 7번으로 로그인했다고 치기

        assertThat(ReauthSession.isValid(session, ME, AT.plusMinutes(1), ReauthSession.FOR_EDIT)).isFalse();
    }

    @Test
    void 확인을_안_했거나_세션이_없으면_403_REAUTH_REQUIRED() {
        assertThatThrownBy(() -> ReauthSession.require(new MockHttpSession(), ME, AT, ReauthSession.FOR_EDIT))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.REAUTH_REQUIRED);
        assertThatThrownBy(() -> ReauthSession.require(null, ME, AT, ReauthSession.FOR_EDIT))
                .extracting("errorCode").isEqualTo(ErrorCode.REAUTH_REQUIRED);
    }

    @Test
    void 지우면_다시_확인해야_함() {
        MockHttpSession session = new MockHttpSession();
        ReauthSession.mark(session, ME, AT);
        ReauthSession.clear(session);

        assertThat(ReauthSession.isValid(session, ME, AT, ReauthSession.FOR_EDIT)).isFalse();
    }

    @Test
    void 세션_값은_바이트로_바꿀_수_있어야_함_배포_서버_세션_DB() throws IOException {
        // Serializable이 아니면 Spring Session JDBC가 세션을 DB에 못 넣어요 (R2)
        try (ObjectOutputStream out = new ObjectOutputStream(new ByteArrayOutputStream())) {
            out.writeObject(new ReauthSession.Mark(ME, AT));
        }
    }
}
