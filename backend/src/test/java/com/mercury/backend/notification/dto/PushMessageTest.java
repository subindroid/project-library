package com.mercury.backend.notification.dto;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/* [7.5] 3단계: 알림 내용 다듬기 (길이 자르기, 다른 사이트 주소 막기) */
class PushMessageTest {

    @Test
    void 제목_100자_내용_300자로_자른다() {
        PushMessage m = new PushMessage("가".repeat(150), "나".repeat(400), "/", "t");
        assertThat(m.title()).hasSize(100);
        assertThat(m.body()).hasSize(300);
    }

    @Test
    void 우리_사이트_주소가_아니면_첫_화면으로() {
        assertThat(new PushMessage("t", "b", "https://evil.example/", "t").url()).isEqualTo("/");
        assertThat(new PushMessage("t", "b", "//evil.example/", "t").url()).isEqualTo("/");
        assertThat(new PushMessage("t", "b", null, "t").url()).isEqualTo("/");
        assertThat(new PushMessage("t", "b", "/events/3", "t").url()).isEqualTo("/events/3");
    }
}
