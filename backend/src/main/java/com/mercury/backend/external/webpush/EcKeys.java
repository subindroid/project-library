package com.mercury.backend.external.webpush;

import java.math.BigInteger;
import java.security.AlgorithmParameters;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECFieldFp;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.ECPoint;
import java.security.spec.ECPrivateKeySpec;
import java.security.spec.ECPublicKeySpec;
import java.util.Arrays;
import java.util.Base64;

/*
 * [7.5] 웹 푸시용 타원곡선(P-256) 키 도구 (자바 기본 기능만, 라이브러리 없음)
 *
 * 웹 푸시에서 키는 "글자"로 오가요 (base64url = A-Z a-z 0-9 - _ 로만 쓴 글자, 끝의 = 없음)
 *   공개키  = 65바이트: 0x04(압축 안 함 표시) + x 32바이트 + y 32바이트  → 글자로 87자
 *   개인키  = 32바이트 숫자 하나                                       → 글자로 43자
 *   auth    = 16바이트                                                 → 글자로 22자
 * 자바의 암호 기능은 "바이트"가 아니라 ECPublicKey 같은 객체를 받아서, 바이트 ↔ 객체를 바꿔 주는 게 이 클래스 일이에요
 */
public final class EcKeys {

    public static final int PUBLIC_KEY_LENGTH = 65;
    public static final int PRIVATE_KEY_LENGTH = 32;

    /* P-256 곡선 정보 (secp256r1 = P-256 = prime256v1, 이름만 다르고 같은 곡선) */
    public static final ECParameterSpec P256 = loadP256();

    private EcKeys() {
    }

    private static ECParameterSpec loadP256() {
        try {
            AlgorithmParameters params = AlgorithmParameters.getInstance("EC");
            params.init(new ECGenParameterSpec("secp256r1"));
            return params.getParameterSpec(ECParameterSpec.class);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("P-256 곡선을 못 읽음", e);   // 자바라면 늘 있어서 사실상 안 일어남
        }
    }

    /* 글자(base64url) → 바이트. 끝에 = 이 붙어 와도 됨. 틀린 글자면 IllegalArgumentException */
    public static byte[] decode(String base64url) {
        return Base64.getUrlDecoder().decode(base64url.strip());
    }

    /* 바이트 → 글자(base64url, = 없음) */
    public static String encode(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /*
     * 65바이트 공개키가 진짜 P-256 곡선 위의 점인지 (y² = x³ + ax + b, p로 나눈 나머지)
     * 아무 65바이트나 받아 주면 암호화할 때 이상하게 실패하거나 약한 키가 될 수 있어서 구독 저장 때 먼저 걸러요
     */
    public static boolean isValidPublicKey(byte[] raw) {
        if (raw == null || raw.length != PUBLIC_KEY_LENGTH || raw[0] != 0x04) {
            return false;
        }
        BigInteger x = new BigInteger(1, Arrays.copyOfRange(raw, 1, 33));
        BigInteger y = new BigInteger(1, Arrays.copyOfRange(raw, 33, 65));
        BigInteger p = ((ECFieldFp) P256.getCurve().getField()).getP();
        if (x.compareTo(p) >= 0 || y.compareTo(p) >= 0) {
            return false;
        }
        BigInteger left = y.multiply(y).mod(p);
        BigInteger right = x.pow(3).add(P256.getCurve().getA().multiply(x)).add(P256.getCurve().getB()).mod(p);
        return left.equals(right);
    }

    /* 65바이트 → 자바 공개키 객체 */
    public static ECPublicKey toPublicKey(byte[] raw) {
        if (!isValidPublicKey(raw)) {
            throw new IllegalArgumentException("P-256 공개키가 아님");
        }
        BigInteger x = new BigInteger(1, Arrays.copyOfRange(raw, 1, 33));
        BigInteger y = new BigInteger(1, Arrays.copyOfRange(raw, 33, 65));
        try {
            return (ECPublicKey) KeyFactory.getInstance("EC").generatePublic(new ECPublicKeySpec(new ECPoint(x, y), P256));
        } catch (GeneralSecurityException e) {
            throw new IllegalArgumentException("공개키를 못 만듦", e);
        }
    }

    /* 32바이트 → 자바 개인키 객체 */
    public static ECPrivateKey toPrivateKey(byte[] raw) {
        if (raw == null || raw.length != PRIVATE_KEY_LENGTH) {
            throw new IllegalArgumentException("개인키는 32바이트");
        }
        try {
            return (ECPrivateKey) KeyFactory.getInstance("EC")
                    .generatePrivate(new ECPrivateKeySpec(new BigInteger(1, raw), P256));
        } catch (GeneralSecurityException e) {
            throw new IllegalArgumentException("개인키를 못 만듦", e);
        }
    }

    /* 자바 공개키 객체 → 65바이트 (x·y가 32바이트보다 짧으면 앞을 0으로 채움) */
    public static byte[] toRaw(ECPublicKey key) {
        byte[] out = new byte[PUBLIC_KEY_LENGTH];
        out[0] = 0x04;
        copy32(key.getW().getAffineX(), out, 1);
        copy32(key.getW().getAffineY(), out, 33);
        return out;
    }

    private static void copy32(BigInteger n, byte[] out, int offset) {
        byte[] b = n.toByteArray();                       // 맨 앞에 부호용 0이 붙거나, 32바이트보다 짧을 수 있음
        int len = Math.min(b.length, 32);
        System.arraycopy(b, b.length - len, out, offset + 32 - len, len);
    }
}
