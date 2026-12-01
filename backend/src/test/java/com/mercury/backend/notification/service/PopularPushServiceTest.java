package com.mercury.backend.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import com.mercury.backend.book.domain.ListType;
import com.mercury.backend.book.repository.BookPopularityRepository;
import com.mercury.backend.book.repository.BookRepository;
import com.mercury.backend.book.service.PopularBookService;
import com.mercury.backend.member.domain.AgeGroup;
import com.mercury.backend.member.domain.Gender;
import com.mercury.backend.member.domain.Member;
import com.mercury.backend.member.repository.MemberRepository;
import com.mercury.backend.member.service.MemberService;
import com.mercury.backend.notification.domain.NotificationLog;
import com.mercury.backend.notification.domain.NotificationType;
import com.mercury.backend.notification.domain.PushSubscription;
import com.mercury.backend.notification.dto.PushMessage;
import com.mercury.backend.notification.dto.PushSendResult;
import com.mercury.backend.notification.repository.NotificationLogRepository;
import com.mercury.backend.notification.repository.PushSubscriptionRepository;

import tools.jackson.databind.json.JsonMapper;

/*
 * [7.5] 6단계: NOTI-02 월 1회 인기 도서 알림
 * 가짜는 인터페이스만: 저장소 5개 + WebPushClient(PushSenderTest.FakeClient)
 */
class PopularPushServiceTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 5, 9, 10);

    private final BookPopularityRepository popularityRepository = mock(BookPopularityRepository.class);
    private final MemberRepository memberRepository = mock(MemberRepository.class);
    private final PushSubscriptionRepository pushRepository = mock(PushSubscriptionRepository.class);
    private final NotificationLogRepository logRepository = mock(NotificationLogRepository.class);
    private final Clock clock = Clock.fixed(ZonedDateTime.of(NOW, SEOUL).toInstant(), SEOUL);
    private final PushSenderTest.FakeClient client = new PushSenderTest.FakeClient(Map.of());

    private final PopularPushService service = new PopularPushService(
            new PopularBookService(popularityRepository, mock(BookRepository.class)),
            new MemberService(memberRepository),
            pushRepository,
            new PushSender(client, pushRepository, JsonMapper.builder().build(), clock),
            new NotificationLogService(logRepository, clock),
            clock);

    private static Member member(long id, AgeGroup age, Gender gender) {
        Member m = Member.createKakao("k" + id, null, "회원" + id, gender, age, true, NOW.minusDays(30));
        ReflectionTestUtils.setField(m, "id", id);
        return m;
    }

    private static PushSubscription sub(long id, long memberId) {
        PushSubscription s = PushSubscription.create(memberId, "https://e/" + id, "p", "a", null, NOW.minusDays(1));
        ReflectionTestUtils.setField(s, "id", id);
        return s;
    }

    private void collectedAt(LocalDateTime at) {
        when(popularityRepository.findLatestCollectedAt(ListType.POPULAR)).thenReturn(Optional.ofNullable(at));
    }

    private void claimOk() {
        when(logRepository.existsByNotificationTypeAndRefKey(NotificationType.POPULAR_MONTHLY, "2026-12")).thenReturn(false);
        when(logRepository.saveAndFlush(any())).thenAnswer(inv -> {
            NotificationLog log = inv.getArgument(0);
            ReflectionTestUtils.setField(log, "id", 31L);
            when(logRepository.findById(31L)).thenReturn(Optional.of(log));
            return log;
        });
    }

    @Test
    void 이번_달_수집이_끝났으면_연령대_성별마다_문구를_달리해서_보낸다() {
        collectedAt(LocalDateTime.of(2026, 12, 5, 3, 4));
        when(memberRepository.findByWithdrawnFalseAndPushPopularEnabledTrue()).thenReturn(List.of(
                member(7, AgeGroup.TWENTIES, Gender.FEMALE), member(8, AgeGroup.FIFTIES_PLUS, Gender.MALE)));
        when(pushRepository.findByMemberIdIn(any())).thenReturn(List.of(sub(100, 7), sub(101, 7), sub(102, 8)));
        claimOk();

        PushSendResult r = service.notifyMonthly();

        assertThat(r).isEqualTo(new PushSendResult(3, 3, 0, 0));
        assertThat(client.payloads).hasSize(3);
        assertThat(client.payloads.get(0)).contains("이번 달 20대 여성이 많이 읽은 책이 나왔어요. 확인해 보세요!")
                .contains("\"url\":\"/books/popular?age=TWENTIES&gender=FEMALE\"")
                .contains("\"tag\":\"popular-2026-12\"");
        assertThat(client.payloads.get(2)).contains("이번 달 50대 이상 남성이 많이 읽은 책이 나왔어요.");

        ArgumentCaptor<NotificationLog> log = ArgumentCaptor.forClass(NotificationLog.class);
        verify(logRepository).saveAndFlush(log.capture());
        assertThat(log.getValue().getNotificationType()).isEqualTo(NotificationType.POPULAR_MONTHLY);
        assertThat(log.getValue().getRefKey()).isEqualTo("2026-12");
        assertThat(log.getValue().getSuccessCount()).isEqualTo(3);      // finish가 채움
    }

    @Test
    void 이번_달_수집_전이면_안_보냄() {
        collectedAt(LocalDateTime.of(2026, 11, 5, 3, 4));   // 지난달 수집이 마지막

        assertThat(service.notifyMonthly()).isEqualTo(PushSendResult.EMPTY);
        verify(memberRepository, never()).findByWithdrawnFalseAndPushPopularEnabledTrue();
        verify(logRepository, never()).saveAndFlush(any());
    }

    @Test
    void 한_번도_수집_안_했으면_안_보냄() {
        collectedAt(null);
        assertThat(service.notifyMonthly()).isEqualTo(PushSendResult.EMPTY);
    }

    @Test
    void 이번_달에_이미_보냈으면_다시_안_보냄() {
        collectedAt(LocalDateTime.of(2026, 12, 5, 3, 4));
        when(memberRepository.findByWithdrawnFalseAndPushPopularEnabledTrue()).thenReturn(List.of(member(7, AgeGroup.TWENTIES, Gender.FEMALE)));
        when(pushRepository.findByMemberIdIn(any())).thenReturn(List.of(sub(100, 7)));
        when(logRepository.existsByNotificationTypeAndRefKey(NotificationType.POPULAR_MONTHLY, "2026-12")).thenReturn(true);

        assertThat(service.notifyMonthly()).isEqualTo(PushSendResult.EMPTY);
        assertThat(client.payloads).isEmpty();
    }

    @Test
    void 받을_기기가_없으면_이번_달_자리도_안_잡음() {
        collectedAt(LocalDateTime.of(2026, 12, 5, 3, 4));
        when(memberRepository.findByWithdrawnFalseAndPushPopularEnabledTrue()).thenReturn(List.of(member(7, AgeGroup.TWENTIES, Gender.FEMALE)));
        when(pushRepository.findByMemberIdIn(any())).thenReturn(List.of());

        assertThat(service.notifyMonthly()).isEqualTo(PushSendResult.EMPTY);
        verify(logRepository, never()).saveAndFlush(any());
    }

    @Test
    void 푸시가_꺼져_있으면_아무것도_안_봄() {
        client.enabled = false;

        assertThat(service.notifyMonthly()).isEqualTo(PushSendResult.EMPTY);
        verify(popularityRepository, never()).findLatestCollectedAt(any());
    }

    @Test
    void 문구는_요구사항_예시_그대로() {
        PushMessage m = PopularPushService.message(AgeGroup.TEENS, Gender.MALE, YearMonth.of(2026, 12));
        assertThat(m.title()).isEqualTo("이번 달 인기 도서");
        assertThat(m.body()).isEqualTo("이번 달 10대 남성이 많이 읽은 책이 나왔어요. 확인해 보세요!");
        assertThat(m.url()).isEqualTo("/books/popular?age=TEENS&gender=MALE");
    }
}
