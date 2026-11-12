package com.mercury.backend.library.service;

import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.library.domain.Library;
import com.mercury.backend.library.domain.LibraryHours;
import com.mercury.backend.library.domain.LibraryStatus;
import com.mercury.backend.library.domain.LibraryType;
import com.mercury.backend.library.dto.LibrarySearchCondition;
import com.mercury.backend.library.dto.LibrarySearchCondition.Quick;
import com.mercury.backend.library.dto.LibrarySearchCondition.Sort;

/*
 * 도서관 찾기 조건 (API-LIB-01·02)
 * 1) from(): 요청 값을 검사하고 계산하기 쉬운 모양으로 바꿈 (틀리면 400 INVALID_INPUT)
 * 2) matches(): 도서관 하나가 조건에 맞는지
 *
 * 규칙 (API 초안 LIB-01 + v2 11/4·11/5)
 * - 운영시간 조건(days, from~to, quick) 중 하나라도 있으면 운영(OPEN) + 운영시간 읽힘(hours_parse_ok)만
 * - from~to = 그 시간 "내내" 열려 있음 (구간 하나가 open <= from, to <= close)
 * - 오늘이 공휴일이면 공휴일 휴관 도서관은 "오늘 요일" 운영으로 안 셈
 */
public class LibrarySearchFilter {

    private static final List<String> DAY_CODES = List.of("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN");
    private static final Set<Integer> ALL_DAYS = Set.of(1, 2, 3, 4, 5, 6, 7);
    private static final LocalTime END_OF_DAY = LocalTime.of(23, 59, 59); // "24:00"
    private static final LocalTime NIGHT_LINE = LocalTime.of(21, 0); // NIGHT 기준 21:00

    // 서울 범위 (데이터 점검 규칙 R3)
    private static final double LAT_MIN = 37.4, LAT_MAX = 37.72, LNG_MIN = 126.7, LNG_MAX = 127.3;

    private static final int DEFAULT_SIZE = 20;
    private static final int MAX_SIZE = 100; // [제안] 한 번에 너무 많이 달라는 요청 막기

    private final String keyword; // 띄어쓰기 뺀 이름·주소 일부, 없으면 null    
    private final String districtCode;
    private final Set<Integer> weekdays; // 1=월 ~ 7=일, 비어 있으면 요일 조건 없음
    private final LocalTime from;
    private final LocalTime to;
    private final Set<Quick> quick;
    private final Set<LibraryType> types;
    private final Double lat;
    private final Double lng;
    private final Double radiusKm;
    private final Sort sort;
    private final int page;
    private final int size;

    private LibrarySearchFilter(String keyword, String districtCode, Set<Integer> weekdays, LocalTime from,
            LocalTime to,
            Set<Quick> quick, Set<LibraryType> types, Double lat, Double lng, Double radiusKm, Sort sort, int page,
            int size) {
        this.keyword = keyword;
        this.districtCode = districtCode;
        this.weekdays = weekdays;
        this.from = from;
        this.to = to;
        this.quick = quick;
        this.types = types;
        this.lat = lat;
        this.lng = lng;
        this.radiusKm = radiusKm;
        this.sort = sort;
        this.page = page;
        this.size = size;
    }

    /* 요청 값 검사 + 바꾸기. 문제가 있으면 detail에 어느 값이 틀렸는지 { "field": "from" } */
    public static LibrarySearchFilter from(LibrarySearchCondition c) {
        // 이름: 앞뒤·중간 띄어쓰기 빼고 비교 ("정독 도서관" → "정독도서관") [제안]
        String keyword = null;
        if (c.keyword() != null && !c.keyword().isBlank()) {
            if (c.keyword().strip().length() > 50) {
                throw invalid("keyword");
            }
            keyword = removeSpaces(c.keyword());
        }

        String districtCode = (c.district() == null || c.district().isBlank()) ? null : c.district().strip();

        Set<Integer> weekdays = new HashSet<>();
        if (c.days() != null) {
            for (String day : c.days()) {
                int index = DAY_CODES.indexOf(day.strip().toUpperCase());
                if (index < 0) {
                    throw invalid("days");
                }
                weekdays.add(index + 1); // "MON" → 1
            }
        }

        // from·to는 둘 다 있거나 둘 다 없거나
        if ((c.from() == null) != (c.to() == null)) {
            throw invalid(c.from() == null ? "from" : "to");
        }
        LocalTime from = parseTime(c.from(), "from");
        LocalTime to = parseTime(c.to(), "to");
        if (from != null && !from.isBefore(to)) {
            throw invalid("to"); // from < to
        }

        // 위치: lat·lng 둘 다 있거나 둘 다 없거나 + 서울 범위
        if ((c.lat() == null) != (c.lng() == null)) {
            throw invalid(c.lat() == null ? "lat" : "lng");
        }
        boolean hasLocation = c.lat() != null;
        if (hasLocation && (c.lat() < LAT_MIN || c.lat() > LAT_MAX)) {
            throw invalid("lat");
        }
        if (hasLocation && (c.lng() < LNG_MIN || c.lng() > LNG_MAX)) {
            throw invalid("lng");
        }

        // 거리 제한은 위치가 있을 때만, 0.5~10km
        if (c.radiusKm() != null && (!hasLocation || c.radiusKm() < 0.5 || c.radiusKm() > 10)) {
            throw invalid("radiusKm");
        }

        // 정렬: 위치가 있으면 기본 DISTANCE, 없으면 NAME. DISTANCE는 위치가 있어야 함
        Sort sort = c.sort() != null ? c.sort() : (hasLocation ? Sort.DISTANCE : Sort.NAME);
        if (sort == Sort.DISTANCE && !hasLocation) {
            throw invalid("sort");
        }

        int page = c.page() == null ? 0 : c.page();
        int size = c.size() == null ? DEFAULT_SIZE : c.size();
        if (page < 0) {
            throw invalid("page");
        }
        if (size < 0 || size > MAX_SIZE) {
            throw invalid("size");
        }

        Set<Quick> quick = (c.quick() == null || c.quick().isEmpty()) ? Set.of() : EnumSet.copyOf(c.quick());
        Set<LibraryType> types = (c.type() == null || c.type().isEmpty()) ? Set.of() : EnumSet.copyOf(c.type());

        return new LibrarySearchFilter(keyword, districtCode, weekdays, from, to, quick, types,
                c.lat(), c.lng(), c.radiusKm(), sort, page, size);
    }

    /**
     * 도서관 하나가 조건에 다 맞나 (AND)
     * 
     * @param openNow    OpenNowCalculator 결과 (true / false / null)
     * @param distanceKm 내 위치에서 거리, 위치가 없거나 도서관 좌표가 없으면 null
     * @param today      오늘 요일 1=월 ~ 7=일
     */
    public boolean matches(Library library, List<LibraryHours> hours, Boolean openNow, Double distanceKm,
            int today, boolean isHoliday) {
        // 전: 이름만
        // if (keyword != null && !removeSpaces(library.getName()).contains(keyword)) {
        // 후: 이름 또는 주소 (주소에 구 이름 포함)
        if (!matchesKeyword(library.getName(), library.getAddress())) {
            return false;
        }
        if (districtCode != null && !districtCode.equals(library.getDistrict().getCode())) {
            return false;
        }
        if (!types.isEmpty() && !types.contains(library.getLibraryType())) {
            return false;
        }
        if (radiusKm != null && (distanceKm == null || distanceKm > radiusKm)) {
            return false; // 좌표 없는 도서관도 빠짐
        }
        if (hasHoursCondition()) {
            if (library.getStatus() != LibraryStatus.OPEN || !library.isHoursParseOk()) {
                return false; // 휴관중·운영시간 모름은 빠짐
            }
            return matchesHours(hours, library.getClosedOnHoliday(), openNow, today, isHoliday);
        }
        return true;
    }

    /* 운영시간 조건만 따로 (테스트에서 도서관 엔티티 없이 부를 수 있게) */
    boolean matchesHours(List<LibraryHours> hours, Boolean closedOnHoliday, Boolean openNow, int today,
            boolean isHoliday) {
        if (quick.contains(Quick.OPEN_NOW) && !Boolean.TRUE.equals(openNow)) {
            return false;
        }
        if (quick.contains(Quick.NIGHT) && !opensLateOnWeekday(hours)) {
            return false;
        }
        if (quick.contains(Quick.WEEKEND) && !opensOnWeekend(hours)) {
            return false;
        }
        if (weekdays.isEmpty() && from == null) {
            return true; // 요일·시간 조건 없음
        }
        Set<Integer> targetDays = weekdays.isEmpty() ? ALL_DAYS : weekdays; // 요일 없이 시간만 → 아무 요일이나 [제안]
        boolean holidayClosedToday = isHoliday && Boolean.TRUE.equals(closedOnHoliday);
        for (LibraryHours h : hours) {
            if (!targetDays.contains(h.getWeekday())) {
                continue;
            }
            if (h.getWeekday() == today && holidayClosedToday) {
                continue; // 오늘은 공휴일이라 쉼
            }
            if (from == null || coversWholeTime(h)) {
                return true;
            }
        }
        return false;
    }

    /* 운영시간 조건(days, from~to, quick)이 하나라도 있나 */
    public boolean hasHoursCondition() {
        return !weekdays.isEmpty() || from != null || !quick.isEmpty();
    }

    public boolean hasLocation() {
        return lat != null;
    }

    public String districtCode() {
        return districtCode;
    }

    public Double lat() {
        return lat;
    }

    public Double lng() {
        return lng;
    }

    public Sort sort() {
        return sort;
    }

    public int page() {
        return page;
    }

    public int size() {
        return size;
    }

    /* 그 시간 내내 열림: open <= from 그리고 to <= close */
    private boolean coversWholeTime(LibraryHours h) {
        return !h.getOpenTime().isAfter(from) && !h.getCloseTime().isBefore(to);
    }

    /* NIGHT: 평일(월~금) 중 하루라도 21:00 넘어서 닫음 */
    private static boolean opensLateOnWeekday(List<LibraryHours> hours) {
        return hours.stream().anyMatch(h -> h.getWeekday() <= 5 && h.getCloseTime().isAfter(NIGHT_LINE));
    }

    /* WEEKEND: 토·일 중 하루라도 운영 */
    private static boolean opensOnWeekend(List<LibraryHours> hours) {
        return hours.stream().anyMatch(h -> h.getWeekday() >= 6);
    }

    /* "18:00" → 18:00, "24:00" → 23:59:59, 형식이 틀리면 400 */
    private static LocalTime parseTime(String text, String field) {
        if (text == null) {
            return null;
        }
        String t = text.strip();
        if (t.equals("24:00")) {
            return END_OF_DAY;
        }
        if (!t.matches("\\d{2}:\\d{2}")) {
            throw invalid(field);
        }
        try {
            return LocalTime.parse(t);
        } catch (DateTimeParseException e) {
            throw invalid(field); // "25:00" 같은 값
        }
    }

    /* 검색어가 이름이나 주소에 들어 있나 (띄어쓰기 무시). 주소엔 "서울특별시 강남구 …"처럼 구 이름도 있어서 구로도 찾힘 */
    boolean matchesKeyword(String name, String address) {
        if (keyword == null) {
            return true;                                                    // 검색어 없으면 통과
        }
        return removeSpaces(name).contains(keyword)
                || (address != null && removeSpaces(address).contains(keyword));
    }

    private static String removeSpaces(String text) {
        return text.replaceAll("\\s+", "");
    }

    private static BusinessException invalid(String field) {
        return new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", field));
    }
}