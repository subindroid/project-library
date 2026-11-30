package com.mercury.backend.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.mercury.backend.external.webpush.WebPushClient;
import com.mercury.backend.external.webpush.WebPushResult;
import com.mercury.backend.external.webpush.WebPushTarget;
import com.mercury.backend.notification.domain.PushSubscription;
import com.mercury.backend.notification.dto.PushMessage;
import com.mercury.backend.notification.dto.PushSendResult;
import com.mercury.backend.notification.repository.PushSubscriptionRepository;

import tools.jackson.databind.json.JsonMapper;

/*
 * [7.5] 3단계: 발송기 (보낸 결과에 따라 구독 지우기·성공 시각·합계)
 * WebPushClient는 Mockito 대신 직접 만든 가짜(FakeClient): 주소마다 결과를 정해 두고, 받은 내용을 모아 둠
 */
class PushSenderTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 1, 5, 30);

    /* 가짜 푸시 클라이언트 */
    static class FakeClient implements WebPushClient {
        boolean enabled = true;
        final Map<String, WebPushResult> results;
        final List<String> payloads = new ArrayList<>();

        FakeClient(Map<String, WebPushResult> results) {
            this.results = results;
        }

        @Override
        public boolean isEnabled() {
            return enabled;
        }

        @Override
        public WebPushResult send(WebPushTarget target, byte[] payload, int ttlSeconds) {
            payloads.add(new String(payload, StandardCharsets.UTF_8));
            return results.getOrDefault(target.endpoint(), WebPushResult.SENT);
        }
    }

    private final PushSubscriptionRepository repository = mock(PushSubscriptionRepository.class);
    private final Clock clock = Clock.fixed(ZonedDateTime.of(NOW, SEOUL).toInstant(), SEOUL);

    private static PushSubscription sub(long id, String endpoint) {
        PushSubscription s = PushSubscription.create(1L, endpoint, "p", "a", null, NOW.minusDays(1));
        ReflectionTestUtils.setField(s, "id", id);
        return s;
    }

    private static final PushMessage MESSAGE = new PushMessage("제목", "내용", "/events/1", "event-lib-1");

    @Test
    void 받음_끝남_실패를_세고_끝난_구독은_지우고_받은_구독은_성공_시각() {
        FakeClient client = new FakeClient(Map.of("https://e/2", WebPushResult.GONE, "https://e/3", WebPushResult.FAILED));
        PushSender sender = new PushSender(client, repository, JsonMapper.builder().build(), clock);

        PushSendResult r = sender.send(List.of(sub(1, "https://e/1"), sub(2, "https://e/2"), sub(3, "https://e/3"),
                sub(4, "https://e/4")), MESSAGE);

        assertThat(r).isEqualTo(new PushSendResult(4, 2, 2, 1));
        verify(repository).deleteByIds(List.of(2L));
        verify(repository).markSuccess(List.of(1L, 4L), NOW);
    }

    @Test
    void 보내는_내용은_sw_js와_약속한_JSON_모양() {
        FakeClient client = new FakeClient(Map.of());
        new PushSender(client, repository, JsonMapper.builder().build(), clock).send(List.of(sub(1, "https://e/1")), MESSAGE);

        assertThat(client.payloads).containsExactly(
                "{\"title\":\"제목\",\"body\":\"내용\",\"url\":\"/events/1\",\"tag\":\"event-lib-1\"}");
    }

    @Test
    void 구독이_없으면_아무것도_안_함() {
        FakeClient client = new FakeClient(Map.of());
        PushSendResult r = new PushSender(client, repository, JsonMapper.builder().build(), clock).send(List.of(), MESSAGE);

        assertThat(r).isEqualTo(PushSendResult.EMPTY);
        assertThat(client.payloads).isEmpty();
    }

    @Test
    void 꺼져_있으면_안_보내고_전부_실패로_셈() {
        FakeClient client = new FakeClient(Map.of());
        client.enabled = false;

        PushSendResult r = new PushSender(client, repository, JsonMapper.builder().build(), clock)
                .send(List.of(sub(1, "https://e/1"), sub(2, "https://e/2")), MESSAGE);

        assertThat(r).isEqualTo(new PushSendResult(2, 0, 2, 0));
        assertThat(client.payloads).isEmpty();
        verify(repository, never()).deleteByIds(anyCollection());
        verify(repository, never()).markSuccess(anyCollection(), any());
    }

    @Test
    void 전체_보내기는_구독_전부() {
        when(repository.findAllByOrderByIdAsc()).thenReturn(List.of(sub(1, "https://e/1"), sub(2, "https://e/2")));
        FakeClient client = new FakeClient(Map.of());

        PushSendResult r = new PushSender(client, repository, JsonMapper.builder().build(), clock).sendToAll(MESSAGE);

        assertThat(r.success()).isEqualTo(2);
    }
}
