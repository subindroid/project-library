package com.mercury.backend.admin.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.mercury.backend.global.config.TimeConfig;
import com.mercury.backend.library.domain.ExternalSource;
import com.mercury.backend.library.domain.LendingType;
import com.mercury.backend.library.domain.Library;
import com.mercury.backend.library.domain.LibraryCodeLink;
import com.mercury.backend.library.domain.LibraryHours;
import com.mercury.backend.library.domain.LibrarySource;
import com.mercury.backend.library.domain.LibraryStatus;
import com.mercury.backend.library.domain.LibraryType;
import com.mercury.backend.library.domain.LinkStatus;
import com.mercury.backend.library.domain.MatchMethod;
import com.mercury.backend.library.domain.ReviewReason;
import com.mercury.backend.library.dto.LibraryAdminView;

/*
 * [8.2] 관리자 도서관 상세 (API-ADM-06. 07·08·09도 저장한 뒤 이 모양으로 돌려줌)
 * 사용자 상세(LIB-03)와 다른 점: 원문(hoursRaw·closedRaw)과 휴관 규칙 칸, 연결 코드, 숨김·직접 입력 여부가 다 보여요
 */
public record AdminLibraryDetailResponse(
        Long id,
        LibrarySource source,
        String name,
        LibraryType libraryType,
        String districtCode,
        String districtName,
        String address,
        String phone,
        String homepageUrl,
        BigDecimal lat,
        BigDecimal lng,
        LibraryStatus status,
        boolean active,
        LendingType lendingType,
        String notice,
        String hoursRaw,               // 운영시간 원문 (서울 데이터 그대로)
        boolean hoursParseOk,
        boolean hoursManual,
        List<DayHours> hours,          // library_hours를 요일별로 묶은 것 (LIB-03과 같은 모양)
        String closedRaw,              // 휴관일 원문
        List<String> closedWeekdays,   // ["MON"] (DB는 "MON,SAT" 글자)
        Boolean closedOnHoliday,       // 모르면 null
        String closedNthRule,          // "2,4:MON" = 둘째·넷째 월요일
        List<CodeLink> codeLinks,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        Long updatedBy) {

    private static final List<String> DAY_CODES = List.of("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN");
    private static final LocalTime END_OF_DAY = LocalTime.of(23, 59, 59);

    public record DayHours(String day, List<Period> periods) {}

    public record Period(String open, String close) {}

    /* 이 도서관에 붙은 외부 코드 한 줄 (서울 일련번호, 정보나루 libCode, NLK) */
    public record CodeLink(Long id, ExternalSource source, String sourceCode, LinkStatus status,
            ReviewReason reviewReason, MatchMethod matchMethod, String extName, String extAddress,
            OffsetDateTime lastSeenAt, OffsetDateTime confirmedAt) {

        static CodeLink from(LibraryCodeLink c) {
            return new CodeLink(c.getId(), c.getSource(), c.getSourceCode(), c.getStatus(), c.getReviewReason(),
                    c.getMatchMethod(), c.getExtName(), c.getExtAddress(), seoul(c.getLastSeenAt()),
                    seoul(c.getConfirmedAt()));
        }
    }

    public static AdminLibraryDetailResponse from(LibraryAdminView view) {
        Library l = view.library();
        return new AdminLibraryDetailResponse(
                l.getId(), l.getSource(), l.getName(), l.getLibraryType(),
                l.getDistrict().getCode(), l.getDistrict().getName(),
                l.getAddress(), l.getPhone(), l.getHomepageUrl(), l.getLat(), l.getLng(),
                l.getStatus(), l.isActive(), l.getLendingType(), l.getNotice(),
                l.getHoursRaw(), l.isHoursParseOk(), l.isHoursManual(), toDayHours(view.hours()),
                l.getClosedRaw(), splitDays(l.getClosedWeekdays()), l.getClosedOnHoliday(), l.getClosedNthRule(),
                view.codeLinks().stream().map(CodeLink::from).toList(),
                seoul(l.getCreatedAt()), seoul(l.getUpdatedAt()), l.getUpdatedBy());
    }

    /* "MON,SAT" → ["MON", "SAT"], null·빈 글자 → [] */
    static List<String> splitDays(String s) {
        if (s == null || s.isBlank()) {
            return List.of();
        }
        return Arrays.stream(s.split(",")).map(String::strip).filter(d -> !d.isEmpty()).toList();
    }

    /* 줄 목록(요일·구간마다 한 줄, 요일 → 구간 순) → 요일별 묶음. LIB-03 LibraryDetailResponse와 같은 방법 */
    static List<DayHours> toDayHours(List<LibraryHours> hours) {
        List<DayHours> result = new ArrayList<>();
        for (LibraryHours h : hours) {
            String day = DAY_CODES.get(h.getWeekday() - 1);   // 1 → "MON"
            Period period = new Period(format(h.getOpenTime()), format(h.getCloseTime()));
            if (!result.isEmpty() && result.getLast().day().equals(day)) {
                result.getLast().periods().add(period);
            } else {
                List<Period> periods = new ArrayList<>();
                periods.add(period);
                result.add(new DayHours(day, periods));
            }
        }
        return result;
    }

    /* 09:00:00 → "09:00", 23:59:59 → "24:00" (ERD 4-7) */
    static String format(LocalTime t) {
        if (t.equals(END_OF_DAY)) {
            return "24:00";
        }
        return String.format("%02d:%02d", t.getHour(), t.getMinute());
    }

    static OffsetDateTime seoul(LocalDateTime t) {
        return t == null ? null : t.atZone(TimeConfig.SEOUL).toOffsetDateTime();
    }
}
