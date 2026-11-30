package com.mercury.backend.external.webpush;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.security.KeyPair;
import java.security.interfaces.ECPublicKey;

import org.junit.jupiter.api.Test;

/* [7.5] 2단계: 키 글자 ↔ 바이트 ↔ 자바 키 객체 */
class EcKeysTest {

    @Test
    void 공개키는_65바이트_87자로_왔다갔다_해도_같다() {
        KeyPair pair = TestKeys.newPair();
        byte[] raw = EcKeys.toRaw((ECPublicKey) pair.getPublic());
        String text = EcKeys.encode(raw);

        assertThat(raw).hasSize(65);
        assertThat(raw[0]).isEqualTo((byte) 0x04);
        assertThat(text).hasSize(87).doesNotContain("=", "+", "/");
        assertThat(EcKeys.toRaw(EcKeys.toPublicKey(EcKeys.decode(text)))).isEqualTo(raw);
    }

    @Test
    void 곡선_위의_점이_아니면_거절() {
        byte[] raw = EcKeys.toRaw((ECPublicKey) TestKeys.newPair().getPublic());
        raw[64] ^= 1;   // y 마지막 비트를 바꾸면 곡선에서 벗어남

        assertThat(EcKeys.isValidPublicKey(raw)).isFalse();
        assertThatThrownBy(() -> EcKeys.toPublicKey(raw)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 길이나_첫_바이트가_틀리면_거절() {
        byte[] raw = EcKeys.toRaw((ECPublicKey) TestKeys.newPair().getPublic());
        byte[] wrongFirst = raw.clone();
        wrongFirst[0] = 0x02;

        assertThat(EcKeys.isValidPublicKey(new byte[64])).isFalse();
        assertThat(EcKeys.isValidPublicKey(wrongFirst)).isFalse();
        assertThat(EcKeys.isValidPublicKey(null)).isFalse();
    }

    @Test
    void 개인키는_32바이트만() {
        assertThatThrownBy(() -> EcKeys.toPrivateKey(new byte[31])).isInstanceOf(IllegalArgumentException.class);
        assertThat(EcKeys.toPrivateKey(EcKeys.decode(TestKeys.privateText(TestKeys.newPair())))).isNotNull();
    }
}
