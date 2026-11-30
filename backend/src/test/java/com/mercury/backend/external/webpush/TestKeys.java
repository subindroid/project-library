package com.mercury.backend.external.webpush;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;

/* [7.5] 테스트용 P-256 키 만들기 (진짜 VAPID 키는 .env에만) */
public final class TestKeys {

    private TestKeys() {
    }

    public static KeyPair newPair() {
        try {
            KeyPairGenerator g = KeyPairGenerator.getInstance("EC");
            g.initialize(new ECGenParameterSpec("secp256r1"));
            return g.generateKeyPair();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /* 공개키 87자 글자 (브라우저 p256dh, VAPID_PUBLIC_KEY와 같은 모양) */
    public static String publicText(KeyPair pair) {
        return EcKeys.encode(EcKeys.toRaw((ECPublicKey) pair.getPublic()));
    }

    /* 개인키 43자 글자 (VAPID_PRIVATE_KEY와 같은 모양) */
    public static String privateText(KeyPair pair) {
        byte[] s = ((ECPrivateKey) pair.getPrivate()).getS().toByteArray();
        byte[] out = new byte[32];
        int len = Math.min(s.length, 32);
        System.arraycopy(s, s.length - len, out, 32 - len, len);
        return EcKeys.encode(out);
    }
}
