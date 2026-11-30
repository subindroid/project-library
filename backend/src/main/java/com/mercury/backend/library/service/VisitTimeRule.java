package com.mercury.backend.library.service;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.library.domain.LibraryHours;

/*
 * [7.1] "마법사에서 고른 요일·시간대에 갈 수 있나" 규칙 (LIB-04, BOOK-05 배지)
 *
 * 요일 3개: WEEKDAY(월~금) / SAT / SUN       ← API v2 LIB-04, 승은 마법사 DAYS와 같은 값
 * 시간대 3개: MORNING 09~12 / AFTERNOON 12~18 / EVENING 18 ~ 21
 *
 * "갈 수 있다" = 고른 (요일, 시간대) 짝 중 하나라도, 그 요일의 운영 구간 하나가 그 시간대와 2시간 이상 겹침
 *   - 2시간 이상 "이어서" (추천 규칙 초안, API v2 LIB-04) → 점심시간으로 끊긴 두 구간을 더하지 않고 구간 하나씩 봐요
 *   - WEEKDAY는 월~금 중 하루라도 되면 됨 [제안] (평일에 한 번 갈 수 있으면 되니까. 월요일 휴관인 곳이 많아서)
 *   - 공휴일·n번째 주 휴관은 안 봐요 (날짜가 아니라 "요일"을 고른 거라서) [제안]
 * 결과는 맞은 짝 이름 목록 ["WEEKDAY_EVENING", "SAT_MORNING"] (API v2 LIB-04 matchedSlots)
 *
 * 테이블이 없는 계산만이라 스프링 부품(@Component)이 아니라 static 메서드로 둬요 (GeoDistance와 같음)
 */
public final class VisitTimeRule {

    static final int MIN_MINUTES = 120;                       // 2시간 이상 이어서
    private static final LocalTime END_OF_DAY = LocalTime.of(23, 59, 59);    // 24:00 마감 (ERD 4-7)

    private VisitTimeRule() {
    }

    /* 요일 묶음 → 그 안의 요일 번호 (1=월 ~ 7=일, library_hours.weekday와 같은 번호) */
    public enum DayGroup {
        WEEKDAY(1, 2, 3, 4, 5), SAT(6), SUN(7);

        private final int[] weekdays;

        DayGroup(int... weekdays) {
            this.weekdays = weekdays;
        }
    }

    /* 시간대 → 시작·끝 (분). 18~22 = 1080~1320분 */
    public enum Slot {
        MORNING(9, 12), AFTERNOON(12, 18), EVENING(18, 21);

        private final int start;
        private final int end;

        Slot(int startHour, int endHour) {
            this.start = startHour * 60;
            this.end = endHour * 60;
        }
    }

    /* 검사를 통과한 요일·시간대 (같은 값 두 번은 한 번으로, 보낸 순서 그대로) */
    public record Choice(List<DayGroup> days, List<Slot> slots) {
    }

    /*
     * 주소의 days·slots 글자 → Choice
     * 둘 다 없으면 null (= 마법사에서 온 게 아님. BOOK-05는 배지를 안 채움)
     * 하나만 있거나, 모르는 글자가 있으면 400 {field: days/slots}
     */
    public static Choice parseOrNull(List<String> days, List<String> slots) {
        boolean noDays = days == null || days.isEmpty();
        boolean noSlots = slots == null || slots.isEmpty();
        if (noDays && noSlots) {
            return null;
        }
        if (noDays) {
            throw invalid("days");
        }
        if (noSlots) {
            throw invalid("slots");
        }
        return new Choice(parse(days, DayGroup.class, "days"), parse(slots, Slot.class, "slots"));
    }

    /* 꼭 있어야 하는 곳(LIB-04)용: 비어 있어도 400 */
    public static Choice parse(List<String> days, List<String> slots) {
        Choice choice = parseOrNull(days, slots);
        if (choice == null) {
            throw invalid("days");
        }
        return choice;
    }

    /* "WEEKDAY" → DayGroup.WEEKDAY. 소문자·앞뒤 공백도 받아 줌, 모르는 글자는 400 */
    private static <E extends Enum<E>> List<E> parse(List<String> values, Class<E> type, String field) {
        Set<E> result = new LinkedHashSet<>();
        for (String v : values) {
            try {
                result.add(Enum.valueOf(type, v.strip().toUpperCase()));
            } catch (IllegalArgumentException | NullPointerException e) {
                throw invalid(field);
            }
        }
        return new ArrayList<>(result);
    }

    /*
     * 이 도서관의 운영 구간 중 고른 짝에 맞는 것 → ["WEEKDAY_EVENING", ...] (요일 순 → 시간대 순)
     * 비어 있으면 "고른 시간엔 못 가요"
     * 운영시간을 못 읽은 도서관(hours_parse_ok = false)·휴관중은 부르는 쪽이 먼저 걸러요
     */
    public static List<String> matchedSlots(List<LibraryHours> hours, Choice choice) {
        List<String> matched = new ArrayList<>();
        for (DayGroup day : choice.days()) {
            for (Slot slot : choice.slots()) {
                if (fits(hours, day, slot)) {
                    matched.add(day.name() + "_" + slot.name());
                }
            }
        }
        return matched;
    }

    /* 이 요일 묶음의 어느 하루라도, 운영 구간 하나가 시간대와 2시간 이상 겹치나 */
    static boolean fits(List<LibraryHours> hours, DayGroup day, Slot slot) {
        for (LibraryHours h : hours) {
            if (!contains(day.weekdays, h.getWeekday())) {
                continue;
            }
            int open = minutes(h.getOpenTime());
            int close = h.getCloseTime().equals(END_OF_DAY) ? 24 * 60 : minutes(h.getCloseTime());
            int overlap = Math.min(close, slot.end) - Math.max(open, slot.start);    // 겹치는 분 (음수면 안 겹침)
            if (overlap >= MIN_MINUTES) {
                return true;
            }
        }
        return false;
    }

    private static int minutes(LocalTime t) {
        return t.getHour() * 60 + t.getMinute();
    }

    private static boolean contains(int[] values, Integer value) {
        for (int v : values) {
            if (value != null && v == value) {
                return true;
            }
        }
        return false;
    }

    private static BusinessException invalid(String field) {
        return new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", field));
    }
}