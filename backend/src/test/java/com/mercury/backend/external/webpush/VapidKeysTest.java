package com.mercury.backend.external.webpush;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.security.KeyPair;

import org.junit.jupiter.api.Test;

/* [7.5] 2단계: VAPID 키 읽기. 둘 다 비면 꺼짐, 반만 있거나 틀리면 서버가 안 켜짐 */
class VapidKeysTest {

    private static final String SUBJECT = "mailto:no-reply@seoro-library.kr";

    @Test
    void 둘_다_비면_꺼짐이고_공개키도_null() {
        VapidKeys keys = new VapidKeys("", "", SUBJECT);

        assertThat(keys.isEnabled()).isFalse();
        assertThat(keys.publicKeyText()).isNull();
    }

    @Test
    void 짝이_맞는_두_키면_켜짐() {
        KeyPair pair = TestKeys.newPair();
        VapidKeys keys = new VapidKeys(TestKeys.publicText(pair), TestKeys.privateText(pair), SUBJECT);

        assertThat(keys.isEnabled()).isTrue();
        assertThat(keys.publicKeyText()).isEqualTo(TestKeys.publicText(pair));
    }

    @Test
    void 하나만_있으면_서버가_안_켜짐() {
        KeyPair pair = TestKeys.newPair();
        assertThatThrownBy(() -> new VapidKeys(TestKeys.publicText(pair), "", SUBJECT))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void 짝이_다른_키면_서버가_안_켜짐() {
        KeyPair a = TestKeys.newPair();
        KeyPair b = TestKeys.newPair();
        assertThatThrownBy(() -> new VapidKeys(TestKeys.publicText(a), TestKeys.privateText(b), SUBJECT))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void 글자_모양이_틀리면_서버가_안_켜짐_오류문구에_키가_안_나옴() {
        KeyPair pair = TestKeys.newPair();
        String broken = "이건키가아님";
        assertThatThrownBy(() -> new VapidKeys(TestKeys.publicText(pair), broken, SUBJECT))
                .isInstanceOf(IllegalStateException.class)
                .message().doesNotContain(broken);
    }

    @Test
    void subject는_mailto나_https만() {
        KeyPair pair = TestKeys.newPair();
        assertThatThrownBy(() -> new VapidKeys(TestKeys.publicText(pair), TestKeys.privateText(pair), "no-reply@seoro-library.kr"))
                .isInstanceOf(IllegalStateException.class);
    }
}
