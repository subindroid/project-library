package com.mercury.backend.external.webpush;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.interfaces.ECPublicKey;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/*
 * [7.5] 테스트 전용: 브라우저 쪽이 하는 "열기"를 그대로 따라 함 (RFC 8291 반대 방향)
 * 서버가 잠근 몸통을 브라우저 개인키 + auth로 열어서 원래 JSON이 나오는지 확인하려고
 */
public final class PushDecrypt {

    private PushDecrypt() {
    }

    public static byte[] open(byte[] body, KeyPair ua, byte[] authSecret) throws Exception {
        ByteBuffer buf = ByteBuffer.wrap(body);
        byte[] salt = new byte[16];
        buf.get(salt);
        int recordSize = buf.getInt();
        int idLen = buf.get() & 0xff;
        byte[] asPublic = new byte[idLen];
        buf.get(asPublic);
        byte[] sealed = new byte[buf.remaining()];
        buf.get(sealed);
        if (recordSize != 4096) {
            throw new IllegalStateException("record size " + recordSize);
        }

        byte[] uaPublic = EcKeys.toRaw((ECPublicKey) ua.getPublic());
        KeyAgreement ka = KeyAgreement.getInstance("ECDH");
        ka.init(ua.getPrivate());
        ka.doPhase(EcKeys.toPublicKey(asPublic), true);
        byte[] ecdh = ka.generateSecret();

        byte[] keyInfo = cat("WebPush: info".getBytes(StandardCharsets.US_ASCII), new byte[] {0}, uaPublic, asPublic);
        byte[] ikm = WebPushCrypto.hkdf(authSecret, ecdh, keyInfo, 32);
        byte[] cek = WebPushCrypto.hkdf(salt, ikm, cat("Content-Encoding: aes128gcm".getBytes(StandardCharsets.US_ASCII), new byte[] {0}), 16);
        byte[] nonce = WebPushCrypto.hkdf(salt, ikm, cat("Content-Encoding: nonce".getBytes(StandardCharsets.US_ASCII), new byte[] {0}), 12);

        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(cek, "AES"), new GCMParameterSpec(128, nonce));
        byte[] padded = c.doFinal(sealed);
        if (padded[padded.length - 1] != 2) {
            throw new IllegalStateException("마지막 레코드 표시(0x02)가 없음");
        }
        return Arrays.copyOf(padded, padded.length - 1);
    }

    private static byte[] cat(byte[]... parts) {
        int n = 0;
        for (byte[] p : parts) {
            n += p.length;
        }
        byte[] out = new byte[n];
        int i = 0;
        for (byte[] p : parts) {
            System.arraycopy(p, 0, out, i, p.length);
            i += p.length;
        }
        return out;
    }
}
