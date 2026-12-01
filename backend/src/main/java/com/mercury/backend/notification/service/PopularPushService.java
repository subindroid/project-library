package com.mercury.backend.notification.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;

import com.mercury.backend.book.service.PopularBookService;
import com.mercury.backend.member.domain.AgeGroup;
import com.mercury.backend.member.domain.Gender;
import com.mercury.backend.member.dto.PushProfile;
import com.mercury.backend.member.service.MemberService;
import com.mercury.backend.notification.domain.NotificationType;
import com.mercury.backend.notification.domain.PushSubscription;
import com.mercury.backend.notification.dto.PushMessage;
import com.mercury.backend.notification.dto.PushSendResult;
import com.mercury.backend.notification.repository.PushSubscriptionRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/*
 * [7.5] NOTI-02 월 1회 인기 도서 알림 (PushScheduler가 매일 09:10에 부름)
 *
 * 흐름
 *   ① 이번 달에 인기 대출을 수집했나? (매월 5일 03:00 수집, 실패하면 관리자가 다시 돌린 날)  아니면 끝
 *   ② 인기 도서 알림 켠 회원(연령대·성별) → 그 회원들 기기                                     없으면 끝
 *   ③ 이번 달 자리 잡기 claim(POPULAR_MONTHLY, "2026-12")                                    이미 보냈으면 끝 (월 1회, DB UQ)
 *   ④ (연령대, 성별)마다 문구 하나: "이번 달 20대 여성이 많이 읽은 책이 나왔어요. 확인해 보세요!" (NOTI-02 ②)
 *      누르면 인기 도서 화면을 그 연령대·성별로 /books/popular?age=TWENTIES&gender=FEMALE (NOTI-02 ④)
 *   ⑤ 기록 숫자 채우기 finish
 * 매일 부르지만 ①·③ 덕분에 한 달에 한 번만 가요. 5일 수집이 실패해 7일에 다시 돌렸으면 7일(또는 8일) 09:10에 감. 
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PopularPushService {

    static final String TITLE = "이번 달 인기 도서";

    private final PopularBookService popularBookService;
    private final MemberService memberService;
    private final PushSubscriptionRepository pushSubscriptionRepository;
    private final PushSender pushSender;
    private final NotificationLogService notificationLogService;
    private final Clock clock;

    public PushSendResult notifyMonthly() {
        YearMonth month = YearMonth.now(clock);
        if (!pushSender.isEnabled()) {
            return PushSendResult.EMPTY; // 키가 없으면 기록도 안 남김 (나중에 키를 넣으면 그 달에 보낼 수 있게)
        }
        // ①
        Optional<LocalDateTime> collected = popularBookService.latestPopularCollectedAt();
        if (collected.isEmpty() || !YearMonth.from(collected.get()).equals(month)) {
            return PushSendResult.EMPTY;
        }
        // ②
        Map<Long, PushProfile> profiles = new HashMap<>();
        for (PushProfile p : memberService.findPopularPushProfiles()) {
            profiles.put(p.memberId(), p);
        }
        if (profiles.isEmpty()) {
            return PushSendResult.EMPTY;
        }
        List<PushSubscription> subs = pushSubscriptionRepository.findByMemberIdIn(profiles.keySet());
        if (subs.isEmpty()) {
            return PushSendResult.EMPTY;
        }
        // ③
        Optional<Long> logId = notificationLogService.claim(NotificationType.POPULAR_MONTHLY, month.toString(), TITLE,
                "이번 달 (연령대) (성별)이 많이 읽은 책이 나왔어요. 확인해 보세요!", null, null);
        if (logId.isEmpty()) {
            return PushSendResult.EMPTY; // 이번 달은 이미 보냄
        }
        // ④ (연령대, 성별)로 묶어서 문구마다 한 번
        Map<String, List<PushSubscription>> groups = new LinkedHashMap<>();
        Map<String, PushProfile> groupProfile = new HashMap<>();
        for (PushSubscription s : subs) {
            PushProfile p = profiles.get(s.getMemberId());
            String key = p.ageGroup() + "/" + p.gender();
            groups.computeIfAbsent(key, k -> new ArrayList<>()).add(s);
            groupProfile.putIfAbsent(key, p);
        }
        PushSendResult total = PushSendResult.EMPTY;
        for (Map.Entry<String, List<PushSubscription>> g : groups.entrySet()) {
            PushProfile p = groupProfile.get(g.getKey());
            total = total.plus(pushSender.send(g.getValue(), message(p.ageGroup(), p.gender(), month)));
        }
        // ⑤
        notificationLogService.finish(logId.get(), total);
        log.info("인기 도서 알림({}): 보냄 {} / 받음 {} / 실패 {}", month, total.target(), total.success(), total.fail());
        return total;
    }

    static PushMessage message(AgeGroup age, Gender gender, YearMonth month) {
        String who = ageLabel(age) + " " + genderLabel(gender);
        return new PushMessage(TITLE, "이번 달 " + who + "이 많이 읽은 책이 나왔어요. 확인해 보세요!",
                "/books/popular?age=" + age + "&gender=" + gender, "popular-" + month);
    }

    static String ageLabel(AgeGroup age) {
        return switch (age) {
            case TEENS -> "10대";
            case TWENTIES -> "20대";
            case THIRTIES -> "30대";
            case FORTIES -> "40대";
            case FIFTIES_PLUS -> "50대 이상";
            case ALL -> "모든 연령"; // 회원은 ALL이 없지만 switch는 빠짐없이 써야 해서
        };
    }

    static String genderLabel(Gender gender) {
        return switch (gender) {
            case FEMALE -> "여성";
            case MALE -> "남성";
            case ALL -> "독자";
        };
    }
}
