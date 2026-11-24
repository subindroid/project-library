package com.mercury.backend.library.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

import com.mercury.backend.global.config.TimeConfig;
import com.mercury.backend.library.domain.LendingType;
import com.mercury.backend.library.domain.Library;
import com.mercury.backend.library.domain.LibraryHours;
import com.mercury.backend.library.domain.LibrarySource;
import com.mercury.backend.library.domain.LibraryStatus;
import com.mercury.backend.library.domain.LibraryType;

/*
 * API-LIB-03 GET /api/libraries/{id} 도서관 상세 응답 (API 초안 2장 + v2 [10/30])
 * 엔티티를 그대로 JSON으로 내보내지 않고 이 모양으로 바꿔서 보냄 (LAZY 구 직렬화 오류 방지, 내보낼 칸만 고르기)
 */
public record LibraryDetailResponse(
        Long id,
        String name,
        String districtName,
        String address,
        String phone,               // 없으면 null → 화면 "정보 없음" (LIB-04 ①)
        String homepageUrl,
        String searchUrl,           // 구 통합도서관 검색 주소 (아직 전부 null)
        BigDecimal lat,
        BigDecimal lng,
        LibraryType libraryType,    // PUBLIC / SMALL / NATIONAL
        LibrarySource source,       // [제안] SEOUL / D4L / MANUAL → 화면 "정보 기준 (출처)" 문구용
        LibraryStatus status,       // CLOSED_TEMP면 화면 "현재 휴관중" (LIB-04 ④)
        Boolean openNow,            // true / false / null(모름)
        LendingType lendingType,
        String notice,
        boolean hoursParseOk,       // false면 화면은 hours 대신 "운영시간 확인 필요"
        List<DayHours> hours,
        String hoursRaw,
        String closedText,          // 휴관일 원문
        boolean holdingsAvailable,  // 소장 조회 가능 (D4L·NLK CONFIRMED 연결 있음)
        boolean favorite,           // 로그인한 회원이 즐겨찾기했나. 비로그인이면 false (5.7)
        List<UpcomingEvent> upcomingEvents,  // [6.3] 안 끝난 행사 최대 3개. 컨트롤러가 withUpcomingEvents로 채움
        int upcomingEventCount,     // [6.3] 안 끝난 행사 전체 수. 3보다 크면 화면이 [더보기] (11/24 승은 리뷰)
        OffsetDateTime updatedAt    // 정보 기준 시각 (NFR-06), +09:00
) {

    private static final List<String> DAY_CODES = List.of("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN");
    private static final LocalTime END_OF_DAY = LocalTime.of(23, 59, 59);

    // 요일 하나: { "day": "MON", "periods": [ { "open": "09:00", "close": "18:00" } ] }
    public record DayHours(String day, List<Period> periods) {}

    public record Period(String open, String close) {}

    // 예정 행사 한 줄 [6.3]
    public record UpcomingEvent(Long id, String title, LocalDate startDate, LocalDate endDate, String timeText) {}

    public static LibraryDetailResponse of(Library library, List<LibraryHours> hours, Boolean openNow,
            boolean holdingsAvailable, boolean favorite) {
        return new LibraryDetailResponse(
                library.getId(),
                library.getName(),
                library.getDistrict().getName(),
                library.getAddress(),
                library.getPhone(),
                library.getHomepageUrl(),
                library.getDistrict().getSearchUrl(),
                library.getLat(),
                library.getLng(),
                library.getLibraryType(),
                library.getSource(),
                library.getStatus(),
                openNow,
                library.getLendingType(),
                library.getNotice(),
                library.isHoursParseOk(),
                toDayHours(hours),
                library.getHoursRaw(),
                library.getClosedRaw(),
                holdingsAvailable,
                favorite,
                List.of(),
                0,
                library.getUpdatedAt().atZone(TimeConfig.SEOUL).toOffsetDateTime());
    }

    /*
     * [6.3] 예정 행사만 바꾼 새 응답 (record는 칸을 못 바꿔서 새로 만들어요)
     * 행사는 event 패키지 일이라 LibraryQueryService가 아니라 컨트롤러가 EventQueryService에 물어보고 여기로 넣어요
     * (event → library 방향만 있게 해서 두 패키지가 서로 부르는 고리를 안 만듦)
     */
    public LibraryDetailResponse withUpcomingEvents(List<UpcomingEvent> events, int totalCount) {
        return new LibraryDetailResponse(id, name, districtName, address, phone, homepageUrl, searchUrl, lat, lng,
                libraryType, source, status, openNow, lendingType, notice, hoursParseOk, hours, hoursRaw, closedText,
                holdingsAvailable, favorite, events, totalCount, updatedAt);
    }

    // 줄 목록(요일·구간마다 한 줄) → 요일별 묶음. hours는 이미 요일 → 구간 순으로 정렬돼서 옴
    private static List<DayHours> toDayHours(List<LibraryHours> hours) {
        List<DayHours> result = new ArrayList<>();
        for (LibraryHours h : hours) {
            String day = DAY_CODES.get(h.getWeekday() - 1);                // 1 → "MON"
            Period period = new Period(format(h.getOpenTime()), format(h.getCloseTime()));
            if (!result.isEmpty() && result.getLast().day().equals(day)) {
                result.getLast().periods().add(period);                     // 같은 요일의 두 번째 구간(점심시간 등)
            } else {
                List<Period> periods = new ArrayList<>();
                periods.add(period);
                result.add(new DayHours(day, periods));
            }
        }
        return result;
    }

    /* 09:00:00 → "09:00", 23:59:59 → "24:00" (ERD 4-7: 화면엔 24:00). 목록 todayHours도 같이 씀(그래서 private 아님) */
    static String format(LocalTime time) {
        if (time.equals(END_OF_DAY)) {
            return "24:00";
        }
        return String.format("%02d:%02d", time.getHour(), time.getMinute());
    }
}