package com.mercury.backend.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import com.mercury.backend.external.webpush.EcKeys;
import com.mercury.backend.external.webpush.TestKeys;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.member.domain.AgeGroup;
import com.mercury.backend.member.domain.Gender;
import com.mercury.backend.member.domain.Member;
import com.mercury.backend.member.repository.MemberRepository;
import com.mercury.backend.member.service.MemberService;
import com.mercury.backend.notification.domain.PushSubscription;
import com.mercury.backend.notification.dto.PushSubscribeRequest;
import com.mercury.backend.notification.repository.PushSubscriptionRepository;

/*
 * [7.5] 2단계: PUSH-02 구독 저장 / PUSH-03 구독 삭제
 * 가짜는 인터페이스 2개: PushSubscriptionRepository, MemberRepository (MemberService는 진짜에 가짜 저장소를 넣어 씀)
 */
class PushDeviceServiceTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 1, 10, 0);
    private static final Long ME = 7L;
    private static final String ENDPOINT = "https://fcm.googleapis.com/fcm/send/abc:APA91b";
    private static final String P256DH = TestKeys.publicText(TestKeys.newPair());
    private static final String AUTH = "tBHItJI5svbpez7KI4CCXg";   // 16바이트

    private final PushSubscriptionRepository pushRepository = mock(PushSubscriptionRepository.class);
    private final MemberRepository memberRepository = mock(MemberRepository.class);
    private final Clock clock = Clock.fixed(ZonedDateTime.of(NOW, SEOUL).toInstant(), SEOUL);
    private final PushDeviceService service = new PushDeviceService(pushRepository,
            new MemberService(memberRepository), clock);

    private Member member(boolean withdrawn) {
        Member m = Member.createKakao("12345", null, "호롱이", Gender.FEMALE, AgeGroup.TWENTIES, true, NOW.minusDays(3));
        ReflectionTestUtils.setField(m, "id", ME);
        ReflectionTestUtils.setField(m, "withdrawn", withdrawn);
        when(memberRepository.findById(ME)).thenReturn(Optional.of(m));
        return m;
    }

    private static PushSubscribeRequest request(String endpoint, String p256dh, String auth) {
        return new PushSubscribeRequest(endpoint, new PushSubscribeRequest.Keys(p256dh, auth));
    }

    @Test
    void 처음_기기면_새로_저장() {
        member(false);
        when(pushRepository.findByEndpoint(ENDPOINT)).thenReturn(Optional.empty());

        service.subscribe(ME, request(ENDPOINT, P256DH, AUTH), "Mozilla/5.0 Chrome");

        ArgumentCaptor<PushSubscription> saved = ArgumentCaptor.forClass(PushSubscription.class);
        verify(pushRepository).save(saved.capture());
        assertThat(saved.getValue().getMemberId()).isEqualTo(ME);
        assertThat(saved.getValue().getEndpoint()).isEqualTo(ENDPOINT);
        assertThat(saved.getValue().getUserAgent()).isEqualTo("Mozilla/5.0 Chrome");
        assertThat(saved.getValue().getCreatedAt()).isEqualTo(NOW);
    }

    @Test
    void 같은_기기면_새_줄_없이_고친다() {
        member(false);
        PushSubscription old = PushSubscription.create(99L, ENDPOINT, "옛키", "옛인증", null, NOW.minusDays(10));
        when(pushRepository.findByEndpoint(ENDPOINT)).thenReturn(Optional.of(old));

        service.subscribe(ME, request(ENDPOINT, P256DH, AUTH), null);

        verify(pushRepository, never()).save(any());
        assertThat(old.getMemberId()).isEqualTo(ME);     // 같은 기기에서 다른 사람이 구독 → 주인 바뀜
        assertThat(old.getP256dh()).isEqualTo(P256DH);
    }

    @Test
    void 기기_이름이_200자보다_길면_자른다() {
        member(false);
        when(pushRepository.findByEndpoint(ENDPOINT)).thenReturn(Optional.empty());

        service.subscribe(ME, request(ENDPOINT, P256DH, AUTH), "a".repeat(300));

        ArgumentCaptor<PushSubscription> saved = ArgumentCaptor.forClass(PushSubscription.class);
        verify(pushRepository).save(saved.capture());
        assertThat(saved.getValue().getUserAgent()).hasSize(200);
    }

    @Test
    void 비로그인이나_탈퇴면_401() {
        assertThatThrownBy(() -> service.subscribe(null, request(ENDPOINT, P256DH, AUTH), null))
                .isInstanceOf(BusinessException.class).extracting("errorCode").isEqualTo(ErrorCode.LOGIN_REQUIRED);

        member(true);
        assertThatThrownBy(() -> service.subscribe(ME, request(ENDPOINT, P256DH, AUTH), null))
                .isInstanceOf(BusinessException.class).extracting("errorCode").isEqualTo(ErrorCode.LOGIN_REQUIRED);
        verify(pushRepository, never()).save(any());
    }

    @Test
    void 푸시_서버가_아닌_주소는_400_endpoint() {
        member(false);
        assertThatThrownBy(() -> service.subscribe(ME, request("https://localhost/api/admin", P256DH, AUTH), null))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> {
                    BusinessException b = (BusinessException) e;
                    assertThat(b.getErrorCode()).isEqualTo(ErrorCode.INVALID_INPUT);
                    assertThat(b.getDetail()).isEqualTo(Map.of("field", "endpoint"));
                });
    }

    @Test
    void 키_모양이_틀리면_400과_어느_칸인지() {
        member(false);
        assertField(request(ENDPOINT, null, AUTH), "keys.p256dh");
        assertField(request(ENDPOINT, "짧음", AUTH), "keys.p256dh");
        assertField(request(ENDPOINT, AUTH, AUTH), "keys.p256dh");                         // 16바이트 = 길이 틀림
        assertField(request(ENDPOINT, P256DH, P256DH), "keys.auth");                      // 65바이트 = 길이 틀림
        assertField(new PushSubscribeRequest(ENDPOINT, null), "keys.p256dh");

        byte[] raw = EcKeys.decode(P256DH);
        raw[64] ^= 1;                                                                      // 곡선 밖의 점
        assertField(request(ENDPOINT, EcKeys.encode(raw), AUTH), "keys.p256dh");
        verify(pushRepository, never()).save(any());
    }

    private void assertField(PushSubscribeRequest req, String field) {
        assertThatThrownBy(() -> service.subscribe(ME, req, null))
                .isInstanceOf(BusinessException.class)
                .extracting("detail").isEqualTo(Map.of("field", field));
    }

    @Test
    void 구독_삭제는_내_것만_지운다() {
        service.unsubscribe(ME, " " + ENDPOINT + " ");

        verify(pushRepository).deleteMine(ME, ENDPOINT);
    }

    @Test
    void 구독_삭제도_비로그인은_401_주소가_없으면_400() {
        assertThatThrownBy(() -> service.unsubscribe(null, ENDPOINT))
                .isInstanceOf(BusinessException.class).extracting("errorCode").isEqualTo(ErrorCode.LOGIN_REQUIRED);
        assertThatThrownBy(() -> service.unsubscribe(ME, ""))
                .isInstanceOf(BusinessException.class).extracting("errorCode").isEqualTo(ErrorCode.INVALID_INPUT);
        verify(pushRepository, never()).deleteMine(anyLong(), anyString());
    }
}
