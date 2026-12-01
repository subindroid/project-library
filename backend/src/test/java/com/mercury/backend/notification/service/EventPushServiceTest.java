package com.mercury.backend.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import com.mercury.backend.event.domain.Event;
import com.mercury.backend.event.domain.EventValues;
import com.mercury.backend.event.domain.MatchStatus;
import com.mercury.backend.event.dto.NewEventGroup;
import com.mercury.backend.event.repository.EventRepository;
import com.mercury.backend.event.service.NewEventService;
import com.mercury.backend.external.webpush.WebPushResult;
import com.mercury.backend.library.domain.Library;
import com.mercury.backend.library.service.LibraryFixtures;
import com.mercury.backend.member.dto.FavoriteMember;
import com.mercury.backend.member.repository.FavoriteLibraryRepository;
import com.mercury.backend.member.repository.MemberRepository;
import com.mercury.backend.member.service.FavoriteService;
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
 * [7.5] 5단계: NOTI-01 관심 도서관 새 행사 알림 (흐름 전체)
 * 가짜는 인터페이스만: 저장소 5개 + WebPushClient(PushSenderTest.FakeClient)
 * 서비스들(NewEventService, FavoriteService, MemberService, PushSender, NotificationLogService)은 진짜
 */
class EventPushServiceTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 1, 5, 20);
    private static final LocalDate TODAY = NOW.toLocalDate();

    private final EventRepository eventRepository = mock(EventRepository.class);
    private final FavoriteLibraryRepository favoriteRepository = mock(FavoriteLibraryRepository.class);
    private final MemberRepository memberRepository = mock(MemberRepository.class);
    private final PushSubscriptionRepository pushRepository = mock(PushSubscriptionRepository.class);
    private final NotificationLogRepository logRepository = mock(NotificationLogRepository.class);
    private final Clock clock = Clock.fixed(ZonedDateTime.of(NOW, SEOUL).toInstant(), SEOUL);
    private final PushSenderTest.FakeClient client = new PushSenderTest.FakeClient(Map.of());

    private final EventPushService service = new EventPushService(
            new NewEventService(eventRepository),
            new FavoriteService(favoriteRepository, null, clock),
            new MemberService(memberRepository),
            pushRepository,
            new PushSender(client, pushRepository, JsonMapper.builder().build(), clock),
            new NotificationLogService(logRepository, clock),
            clock);

    private final Library a = LibraryFixtures.library(12L, "성미산작은도서관");
    private final Library b = LibraryFixtures.library(3L, "마포중앙도서관");

    private static Event event(long id, String title, int startInDays, Library library) {
        LocalDate start = TODAY.plusDays(startInDays);
        EventValues v = new EventValues(title, "장소", null, null, start, start, null, null, null, null, null, null, null, null);
        Event e = Event.create("C" + id, v, library, MatchStatus.MATCHED, false, NOW);
        ReflectionTestUtils.setField(e, "id", id);
        return e;
    }

    private static PushSubscription sub(long id, long memberId) {
        PushSubscription s = PushSubscription.create(memberId, "https://e/" + id, "p", "a", null, NOW.minusDays(1));
        ReflectionTestUtils.setField(s, "id", id);
        return s;
    }

    private void newEvents(Event... events) {
        when(eventRepository.findByNotifiedAtIsNullAndMatchStatusAndHiddenFalseAndEndDateGreaterThanEqual(MatchStatus.MATCHED, TODAY))
                .thenReturn(List.of(events));
    }

    @Test
    void 도서관마다_한_통씩_알림_켠_회원_기기에만() {
        newEvents(event(1, "그림책 읽기", 2, a), event(2, "작가와의 만남", 9, a), event(3, "독서 모임", 5, b));
        // 도서관 12: 회원 7·8 즐겨찾기 / 도서관 3: 회원 8
        when(favoriteRepository.findMembersOfLibraries(List.of(3L, 12L)))
                .thenReturn(List.of(new FavoriteMember(12L, 7L), new FavoriteMember(12L, 8L), new FavoriteMember(3L, 8L)));
        when(memberRepository.findEventPushIds(List.of(7L, 8L))).thenReturn(List.of(7L));   // 8은 행사 알림 끔
        when(pushRepository.findByMemberIdIn(any())).thenReturn(List.of(sub(100, 7L), sub(101, 7L)));   // 7의 기기 2대
        when(logRepository.findByNotificationTypeAndRefKey(NotificationType.EVENT_NEW, "2026-12-01")).thenReturn(Optional.empty());
        when(logRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PushSendResult r = service.notifyNewEvents();

        assertThat(r).isEqualTo(new PushSendResult(2, 2, 0, 0));        // 도서관 12 알림 1통 × 기기 2대
        assertThat(client.payloads).hasSize(2).allSatisfy(p -> assertThat(p)
                .contains("\"title\":\"성미산작은도서관 새 행사\"")
                .contains("「그림책 읽기」 외 1개 행사가 올라왔어요.")
                .contains("\"url\":\"/libraries/12\"")
                .contains("\"tag\":\"event-lib-12\""));
        verify(eventRepository).markNotified(List.of(3L, 1L, 2L), NOW);   // 보낸 곳 없는 도서관 3 행사도 표시

        ArgumentCaptor<NotificationLog> log = ArgumentCaptor.forClass(NotificationLog.class);
        verify(logRepository).save(log.capture());
        assertThat(log.getValue().getRefKey()).isEqualTo("2026-12-01");
        assertThat(log.getValue().getBody()).isEqualTo("도서관 1곳 · 새 행사 2건");
        assertThat(log.getValue().getTargetCount()).isEqualTo(2);
    }

    @Test
    void 새_행사가_없으면_아무것도_안_함() {
        newEvents();

        assertThat(service.notifyNewEvents()).isEqualTo(PushSendResult.EMPTY);
        verify(eventRepository, never()).markNotified(anyCollection(), any());
        verify(favoriteRepository, never()).findMembersOfLibraries(anyCollection());
    }

    @Test
    void 푸시가_꺼져_있으면_표시만_하고_안_보냄() {
        client.enabled = false;
        newEvents(event(1, "그림책 읽기", 2, a));

        assertThat(service.notifyNewEvents()).isEqualTo(PushSendResult.EMPTY);
        verify(eventRepository).markNotified(List.of(1L), NOW);
        verify(favoriteRepository, never()).findMembersOfLibraries(anyCollection());
        verify(logRepository, never()).save(any());
    }

    @Test
    void 받을_사람이_없으면_기록도_안_남김() {
        newEvents(event(1, "그림책 읽기", 2, a));
        when(favoriteRepository.findMembersOfLibraries(List.of(12L))).thenReturn(List.of());

        assertThat(service.notifyNewEvents()).isEqualTo(PushSendResult.EMPTY);
        verify(eventRepository).markNotified(List.of(1L), NOW);
        verify(logRepository, never()).save(any());
    }

    @Test
    void 끝난_구독은_실패로_세고_지운다() {
        PushSenderTest.FakeClient goneClient = new PushSenderTest.FakeClient(Map.of("https://e/100", WebPushResult.GONE));
        EventPushService s = new EventPushService(new NewEventService(eventRepository),
                new FavoriteService(favoriteRepository, null, clock), new MemberService(memberRepository), pushRepository,
                new PushSender(goneClient, pushRepository, JsonMapper.builder().build(), clock),
                new NotificationLogService(logRepository, clock), clock);
        newEvents(event(1, "그림책 읽기", 2, a));
        when(favoriteRepository.findMembersOfLibraries(List.of(12L))).thenReturn(List.of(new FavoriteMember(12L, 7L)));
        when(memberRepository.findEventPushIds(List.of(7L))).thenReturn(List.of(7L));
        when(pushRepository.findByMemberIdIn(any())).thenReturn(List.of(sub(100, 7L)));
        when(logRepository.findByNotificationTypeAndRefKey(any(), any())).thenReturn(Optional.empty());
        when(logRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        assertThat(s.notifyNewEvents()).isEqualTo(new PushSendResult(1, 0, 1, 1));
        verify(pushRepository).deleteByIds(List.of(100L));
    }

    @Test
    void 행사가_하나면_누르면_행사_상세로() {
        PushMessage m = EventPushService.message(new NewEventGroup(12L, "성미산작은도서관",
                List.of(new NewEventGroup.Item(5L, "그림책 읽기", TODAY))));

        assertThat(m.title()).isEqualTo("성미산작은도서관 새 행사");
        assertThat(m.body()).isEqualTo("「그림책 읽기」 행사가 올라왔어요.");
        assertThat(m.url()).isEqualTo("/events/5");
        assertThat(m.tag()).isEqualTo("event-lib-12");
    }
}
