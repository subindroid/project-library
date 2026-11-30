package com.mercury.backend.external.webpush;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.interfaces.ECPublicKey;

import org.junit.jupiter.api.Test;

/*
 * [7.5] 3단계: 암호화가 표준(RFC 8291)과 똑같은지
 * 부록 A 예시: 같은 키·salt·내용을 넣으면 같은 결과가 한 글자도 안 틀리고 나와야 해요
 */
class WebPushCryptoTest {

    // RFC 8291 Appendix A 값 그대로
    private static final String PLAINTEXT = "When I grow up, I want to be a watermelon";
    private static final String AS_PRIVATE = "yfWPiYE-n46HLnH0KqZOF1fJJU3MYrct3AELtAQ-oRw";
    private static final String AS_PUBLIC = "BP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A8";
    private static final String UA_PUBLIC = "BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4";
    private static final String SALT = "DGv6ra1nlYgDCS1FRnbzlw";
    private static final String AUTH = "BTBZMqHH6r4Tts7J_aSIgg";
    private static final String EXPECTED = "DGv6ra1nlYgDCS1FRnbzlwAAEABBBP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A_yl95bQpu6cVPTpK4Mqgkf1CXztLVBSt2Ks3oZwbuwXPXLWyouBWLVWGNWQexSgSxsj_Qulcy4a-fN";

    @Test
    void RFC_8291_부록A_예시와_똑같다() {
        KeyPair as = new KeyPair(EcKeys.toPublicKey(EcKeys.decode(AS_PUBLIC)), EcKeys.toPrivateKey(EcKeys.decode(AS_PRIVATE)));

        byte[] body = WebPushCrypto.encrypt(PLAINTEXT.getBytes(StandardCharsets.UTF_8), EcKeys.decode(UA_PUBLIC),
                EcKeys.decode(AUTH), as, EcKeys.decode(SALT));

        assertThat(EcKeys.encode(body)).isEqualTo(EXPECTED);
    }

    @Test
    void 브라우저_키로_열면_원래_내용이_나온다() throws Exception {
        KeyPair ua = TestKeys.newPair();
        byte[] auth = EcKeys.decode("tBHItJI5svbpez7KI4CCXg");
        String json = "{\"title\":\"서로\",\"body\":\"한글도 잘 가요\",\"url\":\"/events/1\",\"tag\":\"t\"}";

        byte[] body = WebPushCrypto.encrypt(json.getBytes(StandardCharsets.UTF_8),
                EcKeys.toRaw((ECPublicKey) ua.getPublic()), auth);

        assertThat(new String(PushDecrypt.open(body, ua, auth), StandardCharsets.UTF_8)).isEqualTo(json);
    }

    @Test
    void 같은_내용도_보낼_때마다_다르게_잠긴다() {
        byte[] uaPublic = EcKeys.toRaw((ECPublicKey) TestKeys.newPair().getPublic());
        byte[] auth = new byte[16];
        byte[] a = WebPushCrypto.encrypt("같은 내용".getBytes(StandardCharsets.UTF_8), uaPublic, auth);
        byte[] b = WebPushCrypto.encrypt("같은 내용".getBytes(StandardCharsets.UTF_8), uaPublic, auth);

        assertThat(a).isNotEqualTo(b);   // 키 한 쌍·salt를 매번 새로 만들어서
    }

    @Test
    void 너무_긴_내용은_거절() {
        byte[] uaPublic = EcKeys.toRaw((ECPublicKey) TestKeys.newPair().getPublic());
        assertThatThrownBy(() -> WebPushCrypto.encrypt(new byte[WebPushCrypto.MAX_PLAINTEXT + 1], uaPublic, new byte[16]))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 키_도구가_RFC_예시_공개키를_그대로_되돌린다() {
        ECPublicKey key = EcKeys.toPublicKey(EcKeys.decode(UA_PUBLIC));
        assertThat(EcKeys.encode(EcKeys.toRaw(key))).isEqualTo(UA_PUBLIC);
    }
}
