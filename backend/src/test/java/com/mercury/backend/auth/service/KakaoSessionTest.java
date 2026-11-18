package com.mercury.backend.auth.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectOutputStream;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import com.mercury.backend.external.kakao.KakaoProfile;

/* 카카오 로그인 중 세션 값(state, 가입 대기) 테스트. MockHttpSession = 테스트용 가짜 세션 */
class KakaoSessionTest {

    @Test
    void state는_같아야_통과하고_한_번_쓰면_지워진다() {
        MockHttpSession session = new MockHttpSession();
        String state = KakaoSession.newState(session);

        assertThat(state).hasSize(43); // 32바이트 → URL용 Base64 43글자
        assertThat(KakaoSession.checkAndClearState(session, state)).isTrue();
        assertThat(KakaoSession.checkAndClearState(session, state)).isFalse(); // 두 번째는 없음
    }

    @Test
    void state가_다르거나_없으면_실패() {
        MockHttpSession session = new MockHttpSession();
        KakaoSession.newState(session);

        assertThat(KakaoSession.checkAndClearState(session, "남이-만든-state")).isFalse();
        assertThat(KakaoSession.checkAndClearState(new MockHttpSession(), null)).isFalse();
    }

    @Test
    void 가입_대기를_적고_꺼내고_지운다() {
        MockHttpSession session = new MockHttpSession();
        KakaoSession.savePending(session, new KakaoProfile("123", "책읽는사람", null));

        assertThat(KakaoSession.getPending(session)).isEqualTo(new KakaoSession.Pending("123", "책읽는사람", null));
        KakaoSession.clearPending(session);
        assertThat(KakaoSession.getPending(session)).isNull();
    }

    @Test
    void 가입_대기는_바이트로_바꿀_수_있다_세션_DB_저장용() throws IOException {
        // 배포 때 Spring Session JDBC는 세션 값을 바이트로 바꿔 DB에 넣음 → Serializable이 아니면 오류
        try (ObjectOutputStream out = new ObjectOutputStream(new ByteArrayOutputStream())) {
            out.writeObject(new KakaoSession.Pending("123", "a", "<https://k.kakaocdn.net/p.jpg>"));
        }
    }
}