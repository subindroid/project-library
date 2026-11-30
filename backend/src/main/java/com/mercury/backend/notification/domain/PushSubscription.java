package com.mercury.backend.notification.domain;

import java.time.LocalDateTime;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/*
 * [7.5] push_subscription: 웹 푸시 구독 (ERD v9 4-16)
 * 브라우저가 "알림 허용"을 받으면 구독 정보 3개를 만들어 줘요
 *   endpoint = 그 브라우저의 푸시 서버 주소 (크롬은 https://fcm.googleapis.com/..., 아이폰은 https://web.push.apple.com/...)
 *   p256dh   = 알림 내용을 암호화할 때 쓰는 브라우저 공개키
 *   auth     = 암호화 인증값 (16바이트)
 * 기기·브라우저마다 endpoint가 달라서 회원 1 : 구독 N (폰·노트북 각각)
 * 회원은 번호(memberId)만 들고 있음: FavoriteLibrary와 같은 이유 (세션 번호를 그대로 넣으면 돼서 회원을 안 읽어도 됨)
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PushSubscription {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long memberId;
    private String endpoint;             // UQ: 같은 기기·브라우저는 다시 허용해도 같은 값
    private String p256dh;
    private String auth;
    private String userAgent;            // 어떤 기기인지 (아이폰 수신 문제 확인용), 없으면 null
    private LocalDateTime createdAt;
    private LocalDateTime lastSuccessAt; // 마지막 발송 성공 (한 번도 성공 못 했으면 null)

    public static PushSubscription create(Long memberId, String endpoint, String p256dh, String auth,
            String userAgent, LocalDateTime now) {
        PushSubscription s = new PushSubscription();
        s.memberId = memberId;
        s.endpoint = endpoint;
        s.p256dh = p256dh;
        s.auth = auth;
        s.userAgent = userAgent;
        s.createdAt = now;
        return s;
    }

    /*
     * 같은 endpoint로 다시 구독: 키가 바뀌었을 수 있어서 새 값으로 덮어씀
     * 같은 기기에서 다른 사람이 로그인해 구독하면 주인(memberId)도 그 사람으로 바뀜 [제안]
     *   → 한 기기에는 마지막으로 구독한 사람 알림만 가요 (앞사람 알림이 남의 폰에 뜨지 않게)
     */
    public void renew(Long memberId, String p256dh, String auth, String userAgent, LocalDateTime now) {
        this.memberId = memberId;
        this.p256dh = p256dh;
        this.auth = auth;
        this.userAgent = userAgent;
        this.createdAt = now;
    }

    /* 푸시 서버가 받았다고(201) 하면 */
    public void markSuccess(LocalDateTime now) {
        this.lastSuccessAt = now;
    }
}
