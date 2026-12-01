package com.mercury.backend.notification.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.mercury.backend.event.dto.NewEventGroup;
import com.mercury.backend.event.service.NewEventService;
import com.mercury.backend.member.dto.FavoriteMember;
import com.mercury.backend.member.service.FavoriteService;
import com.mercury.backend.member.service.MemberService;
import com.mercury.backend.notification.domain.NotificationType;
import com.mercury.backend.notification.domain.PushSubscription;
import com.mercury.backend.notification.dto.PushMessage;
import com.mercury.backend.notification.dto.PushSendResult;
import com.mercury.backend.notification.repository.PushSubscriptionRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/*
 * [7.5] NOTI-01 관심(즐겨찾기) 도서관 새 행사 알림. PushScheduler가 매일 09:00에 불러요 (행사 수집은 05:00)
 *
 * 흐름 (예: 오늘 OO도서관에 새 행사 2개, 그 도서관을 즐겨찾기한 회원 3명 중 2명이 행사 알림 켬, 그 2명의 기기 3대)
 *   ① 새 행사를 도서관별로 묶음                 NewEventService.findUnnotified   → [OO도서관: 행사 2개]
 *   ② 그 행사들을 "알림 보냄"으로 먼저 표시      NewEventService.markNotified     → 내일 또 안 감
 *   ③ 그 도서관을 즐겨찾기한 회원                FavoriteService                  → 회원 3명
 *   ④ 그중 탈퇴 안 했고 행사 알림 켠 회원        MemberService                    → 2명
 *   ⑤ 그 회원들 구독(기기)                       PushSubscriptionRepository       → 3대
 *   ⑥ 도서관마다 알림 하나 (행사 여러 개면 묶어서, NOTI-01 ③)  PushSender          → 3대에 1통씩
 *   ⑦ 그 날 기록에 더하기 (EVENT_NEW, 날짜)      NotificationLogService.addDaily
 *
 * ②를 보내기 "전에" 하는 이유 [제안]: 보내다 서버가 멈춰도 다음 날 같은 알림이 또 가지 않게 (빠지는 쪽이 낫다고 봄)
 * 푸시가 꺼져 있으면(VAPID 키 없음) ②까지만: 나중에 키를 넣었을 때 옛 행사 알림이 한꺼번에 가지 않게
 * 회원 한 명이 즐겨찾기한 도서관 3곳에 새 행사가 있으면 알림 3개 (도서관마다 tag가 달라서 따로 보임)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EventPushService {

    static final String LOG_TITLE = "관심 도서관 새 행사";

    private final NewEventService newEventService;
    private final FavoriteService favoriteService;
    private final MemberService memberService;
    private final PushSubscriptionRepository pushSubscriptionRepository;
    private final PushSender pushSender;
    private final NotificationLogService notificationLogService;
    private final Clock clock;

    public PushSendResult notifyNewEvents() {
        LocalDate today = LocalDate.now(clock);
        LocalDateTime now = LocalDateTime.now(clock);

        // ① 새 행사 (도서관별)
        List<NewEventGroup> groups = newEventService.findUnnotified(today);
        if (groups.isEmpty()) {
            return PushSendResult.EMPTY;
        }
        // ② 먼저 표시
        // 알림 일괄 발송을 위해 flatMap으로 이벤트 목록을 꺼내 id값만 뽑아내서 수집.
        List<Long> eventIds = groups.stream().flatMap(g -> g.events().stream()).map(NewEventGroup.Item::id).toList();
        newEventService.markNotified(eventIds, now);
        if (!pushSender.isEnabled()) {
            log.info("새 행사 {}건 알림 보냄으로만 표시 (웹 푸시 꺼짐)", eventIds.size());
            return PushSendResult.EMPTY;
        }

        // ③ 즐겨찾기한 회원 → ④ 알림 켠 회원만
        List<Long> libraryIds = groups.stream().map(NewEventGroup::libraryId).toList();
        List<FavoriteMember> pairs = favoriteService.findMembersOfLibraries(libraryIds);
        Set<Long> allowed = new HashSet<>(memberService.findEventPushIds(
                pairs.stream().map(FavoriteMember::memberId).distinct().toList()));
        if (allowed.isEmpty()) {
            return PushSendResult.EMPTY;
        }
        Map<Long, List<Long>> membersByLibrary = new HashMap<>();
        for (FavoriteMember p : pairs) {
            if (allowed.contains(p.memberId())) {
                membersByLibrary.computeIfAbsent(p.libraryId(), k -> new ArrayList<>()).add(p.memberId());
            }
        }

        // ⑤ 회원별 구독
        Map<Long, List<PushSubscription>> subsByMember = new HashMap<>();
        for (PushSubscription s : pushSubscriptionRepository.findByMemberIdIn(allowed)) {
            subsByMember.computeIfAbsent(s.getMemberId(), k -> new ArrayList<>()).add(s);
        }

        // ⑥ 도서관마다 한 통
        PushSendResult total = PushSendResult.EMPTY;
        int libraries = 0;
        int events = 0;
        for (NewEventGroup g : groups) {
            List<PushSubscription> targets = new ArrayList<>();
            for (Long memberId : membersByLibrary.getOrDefault(g.libraryId(), List.of())) {
                targets.addAll(subsByMember.getOrDefault(memberId, List.of()));
            }
            if (targets.isEmpty()) {
                continue;
            }
            total = total.plus(pushSender.send(targets, message(g)));
            libraries++;
            events += g.events().size();
        }

        // ⑦ 기록
        if (total.target() > 0) {
            notificationLogService.addDaily(NotificationType.EVENT_NEW, today.toString(), LOG_TITLE,
                    "도서관 " + libraries + "곳 · 새 행사 " + events + "건", total);
        }
        log.info("새 행사 알림: 도서관 {}곳 · 보냄 {} / 받음 {} / 실패 {}", libraries, total.target(), total.success(), total.fail());
        return total;
    }

    /*
     * 알림 문구 [제안]
     * 1개: 제목 "OO도서관 새 행사" / 내용 "「그림책 읽기」 행사가 올라왔어요." → 누르면 행사 상세 /events/{id}
     * (NOTI-01 ②)
     * 여러 개: 내용 "「그림책 읽기」 외 2개 행사가 올라왔어요." → 누르면 도서관 상세 /libraries/{id} (예정 행사 목록이
     * 있음)
     */
    static PushMessage message(NewEventGroup g) {
        NewEventGroup.Item first = g.events().get(0);
        int n = g.events().size();
        String body = n == 1
                ? "「" + first.title() + "」 행사가 올라왔어요."
                : "「" + first.title() + "」 외 " + (n - 1) + "개 행사가 올라왔어요.";
        String url = n == 1 ? "/events/" + first.id() : "/libraries/" + g.libraryId();
        return new PushMessage(g.libraryName() + " 새 행사", body, url, "event-lib-" + g.libraryId());
    }
}
