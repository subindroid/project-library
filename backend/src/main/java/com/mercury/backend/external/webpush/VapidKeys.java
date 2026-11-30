package com.mercury.backend.external.webpush;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.Signature;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;

/*
 * [7.5] VAPID 키 (우리 서버의 "푸시 보내는 사람" 증명, .env의 VAPID_PUBLIC_KEY·VAPID_PRIVATE_KEY)
 *
 * 흐름: ① 화면이 공개키를 받아(PUSH-01) 브라우저 구독을 만들 때 넣음 → 그 구독은 "이 공개키 주인만 보낼 수 있음"
 *       ② 서버가 보낼 때 개인키로 서명(3단계 VapidJwt) → 푸시 서버가 공개키로 서명을 확인
 * 그래서 키를 바꾸면 그 전에 만든 구독은 전부 못 써요 (배포 뒤에는 바꾸지 않기)
 *
 * 둘 다 비어 있으면 "푸시 꺼짐" (승은 PC처럼 키가 없어도 서버는 켜져야 해서)
 * 하나만 있거나 모양이 틀리거나 짝이 안 맞으면 서버가 안 켜져요 (조용히 꺼져 있으면 왜 안 오는지 찾기 어려워서)
 * 개인키는 로그·응답 어디에도 안 내보냄 (NFR-01)
 */
@Slf4j
@Component
public class VapidKeys {

    private final boolean enabled;
    private final String publicKeyText;      // 화면에 줄 글자 그대로 (87자)
    private final byte[] publicKeyRaw;       // 65바이트
    private final ECPrivateKey privateKey;
    private final String subject;            // 푸시 서버가 문제 있을 때 연락할 곳 (mailto: 또는 https:)

    public VapidKeys(@Value("${app.push.vapid-public-key:}") String publicKey,
            @Value("${app.push.vapid-private-key:}") String privateKey,
            @Value("${app.push.subject:mailto:no-reply@seoro-library.kr}") String subject) {
        boolean noPublic = publicKey == null || publicKey.isBlank();
        boolean noPrivate = privateKey == null || privateKey.isBlank();
        this.subject = subject;
        if (noPublic && noPrivate) {
            log.info("VAPID 키가 비어 있어서 웹 푸시는 꺼져 있어요 (.env의 VAPID_PUBLIC_KEY·VAPID_PRIVATE_KEY)");
            this.enabled = false;
            this.publicKeyText = null;
            this.publicKeyRaw = null;
            this.privateKey = null;
            return;
        }
        if (noPublic || noPrivate) {
            throw new IllegalStateException("VAPID_PUBLIC_KEY와 VAPID_PRIVATE_KEY는 둘 다 넣거나 둘 다 비워야 해요");
        }
        if (!subject.startsWith("mailto:") && !subject.startsWith("https://")) {
            throw new IllegalStateException("app.push.subject는 mailto: 또는 https:// 로 시작해야 해요");
        }
        try {
            this.publicKeyRaw = EcKeys.decode(publicKey);
            ECPublicKey pub = EcKeys.toPublicKey(publicKeyRaw);
            this.privateKey = EcKeys.toPrivateKey(EcKeys.decode(privateKey));
            checkPair(pub, this.privateKey);
        } catch (IllegalArgumentException e) {
            // e.getMessage()에 키 글자가 들어가지 않게 우리 문구만 씀
            throw new IllegalStateException("VAPID 키 모양이 틀렸어요 (npx web-push generate-vapid-keys 로 만든 두 줄을 그대로 넣기)");
        }
        this.publicKeyText = EcKeys.encode(publicKeyRaw);
        this.enabled = true;
        log.info("웹 푸시 켜짐 (VAPID 공개키 앞 8자: {}...)", publicKeyText.substring(0, 8));
    }

    /* 개인키로 서명한 것을 공개키로 확인해 봄 → 두 키가 한 쌍인지 */
    private static void checkPair(ECPublicKey pub, ECPrivateKey priv) {
        try {
            byte[] data = "seoro-vapid-check".getBytes(StandardCharsets.UTF_8);
            Signature signer = Signature.getInstance("SHA256withECDSA");
            signer.initSign(priv);
            signer.update(data);
            byte[] sig = signer.sign();
            Signature verifier = Signature.getInstance("SHA256withECDSA");
            verifier.initVerify(pub);
            verifier.update(data);
            if (!verifier.verify(sig)) {
                throw new IllegalArgumentException("짝이 안 맞음");
            }
        } catch (GeneralSecurityException e) {
            throw new IllegalArgumentException("서명 확인 실패");
        }
    }

    public boolean isEnabled() {
        return enabled;
    }

    /* PUSH-01이 화면에 주는 값. 꺼져 있으면 null */
    public String publicKeyText() {
        return publicKeyText;
    }

    byte[] publicKeyRaw() {
        return publicKeyRaw;
    }

    ECPrivateKey privateKey() {
        return privateKey;
    }

    String subject() {
        return subject;
    }
}
