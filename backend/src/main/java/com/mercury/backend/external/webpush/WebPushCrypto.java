package com.mercury.backend.external.webpush;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/*
 * [7.5] 웹 푸시 알림 내용 암호화 (RFC 8291 + RFC 8188 "aes128gcm"). 자바 기본 기능만 씀
 *
 * 왜 암호화? 알림은 구글·애플 푸시 서버를 거쳐 가요. 그 서버들도 내용을 못 읽게 "브라우저만 열 수 있는 상자"에 넣어요
 *   브라우저가 준 공개키(p256dh) + 인증값(auth)으로 잠그면, 그 브라우저의 개인키로만 열려요
 *
 * 순서 (RFC 8291 3장, 숫자는 바이트 수)
 *   ① 이번 한 번만 쓸 키 한 쌍(as)을 새로 만듦                       → 알림마다 다른 키
 *   ② ECDH: as 개인키 × 브라우저 공개키 = 둘만 아는 비밀 32
 *   ③ HKDF로 섞기: auth, 공개키 2개를 넣어 IKM 32
 *   ④ 무작위 salt 16 + IKM → 내용 키(CEK) 16 + nonce 12
 *   ⑤ AES-128-GCM으로 (내용 + 끝 표시 0x02) 잠그기
 *   ⑥ 앞머리(salt 16 + 레코드 크기 4 + 키 길이 1 + as 공개키 65) + 잠근 내용 = 보낼 몸통
 * 맞게 했는지는 RFC 8291 부록 A의 예시 값과 한 글자까지 같은지로 확인해요 (WebPushCryptoTest)
 */
public final class WebPushCrypto {

    static final int RECORD_SIZE = 4096;           // 레코드 하나 최대 크기 (푸시 서버들이 4096까지 받음)
    static final int HEADER_SIZE = 16 + 4 + 1 + 65; // 86
    static final int TAG_SIZE = 16;                // AES-GCM이 붙이는 확인값
    /* 내용(JSON)이 이보다 길면 한 레코드에 안 들어가요 (4096 - 86 - 16 - 끝 표시 1) */
    public static final int MAX_PLAINTEXT = RECORD_SIZE - HEADER_SIZE - TAG_SIZE - 1;

    private static final SecureRandom RANDOM = new SecureRandom();

    private WebPushCrypto() {
    }

    /* 보통 쓰는 입구: 키 한 쌍과 salt를 새로 만들어서 잠금 */
    public static byte[] encrypt(byte[] plaintext, byte[] uaPublic, byte[] authSecret) {
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        return encrypt(plaintext, uaPublic, authSecret, newKeyPair(), salt);
    }

    /* 테스트에서 RFC 예시 키·salt를 넣으려고 나눠 둔 입구 (같은 패키지에서만) */
    static byte[] encrypt(byte[] plaintext, byte[] uaPublic, byte[] authSecret, KeyPair as, byte[] salt) {
        if (plaintext.length > MAX_PLAINTEXT) {
            throw new IllegalArgumentException("알림 내용이 너무 김: " + plaintext.length + "바이트");
        }
        try {
            byte[] asPublic = EcKeys.toRaw((ECPublicKey) as.getPublic());

            // ② 둘만 아는 비밀
            KeyAgreement ka = KeyAgreement.getInstance("ECDH");
            ka.init(as.getPrivate());
            ka.doPhase(EcKeys.toPublicKey(uaPublic), true);
            byte[] ecdhSecret = ka.generateSecret();

            // ③ key_info = "WebPush: info" 0x00 브라우저공개키 서버공개키
            byte[] keyInfo = concat("WebPush: info".getBytes(StandardCharsets.US_ASCII), new byte[] {0}, uaPublic, asPublic);
            byte[] ikm = hkdf(authSecret, ecdhSecret, keyInfo, 32);

            // ④ 내용 키와 nonce
            byte[] cek = hkdf(salt, ikm, info("aes128gcm"), 16);
            byte[] nonce = hkdf(salt, ikm, info("nonce"), 12);

            // ⑤ 내용 뒤에 0x02(= 마지막 레코드라는 표시)를 붙여 잠금
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(cek, "AES"), new GCMParameterSpec(TAG_SIZE * 8, nonce));
            byte[] sealed = cipher.doFinal(concat(plaintext, new byte[] {2}));

            // ⑥ 앞머리 + 잠근 내용
            ByteBuffer body = ByteBuffer.allocate(HEADER_SIZE + sealed.length);
            body.put(salt);
            body.putInt(RECORD_SIZE);               // 4바이트, 큰 자리부터
            body.put((byte) asPublic.length);       // 65
            body.put(asPublic);
            body.put(sealed);
            return body.array();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("웹 푸시 암호화 실패", e);
        }
    }

    /* "Content-Encoding: <이름>" 0x00 */
    private static byte[] info(String name) {
        return concat(("Content-Encoding: " + name).getBytes(StandardCharsets.US_ASCII), new byte[] {0});
    }

    /*
     * HKDF (RFC 5869) 결과 32바이트 이하만 필요해서 한 번만 돌리는 짧은 판
     *   PRK = HMAC(salt, ikm)          ← 추출
     *   OKM = HMAC(PRK, info + 0x01)   ← 늘리기 (첫 블록만), 앞에서 length만큼
     */
    static byte[] hkdf(byte[] salt, byte[] ikm, byte[] info, int length) throws GeneralSecurityException {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(salt, "HmacSHA256"));
        byte[] prk = mac.doFinal(ikm);
        mac.init(new SecretKeySpec(prk, "HmacSHA256"));
        mac.update(info);
        mac.update((byte) 1);
        return Arrays.copyOf(mac.doFinal(), length);
    }

    static KeyPair newKeyPair() {
        try {
            KeyPairGenerator g = KeyPairGenerator.getInstance("EC");
            g.initialize(new ECGenParameterSpec("secp256r1"));
            return g.generateKeyPair();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("키를 못 만듦", e);
        }
    }

    private static byte[] concat(byte[]... parts) {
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
