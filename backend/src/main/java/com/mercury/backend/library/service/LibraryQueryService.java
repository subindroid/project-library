package com.mercury.backend.library.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.global.common.PageResponse;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.library.domain.ExternalSource;
import com.mercury.backend.library.domain.Library;
import com.mercury.backend.library.domain.LibraryHours;
import com.mercury.backend.library.domain.LinkStatus;
import com.mercury.backend.library.domain.LendingType;
import com.mercury.backend.library.domain.LibraryStatus;
import com.mercury.backend.library.dto.VisitableCondition;
import com.mercury.backend.library.dto.VisitableLibrariesResponse;
import com.mercury.backend.library.dto.VisitableLibrariesResponse.Basis;
import com.mercury.backend.library.dto.LibraryDetailResponse;
import com.mercury.backend.library.dto.LibraryOpenInfo;
import com.mercury.backend.library.dto.LibrarySearchCondition;
import com.mercury.backend.library.dto.LibrarySearchCondition.Sort;
import com.mercury.backend.library.dto.LibrarySummaryResponse;
import com.mercury.backend.library.repository.DistrictRepository;
import com.mercury.backend.library.repository.HolidayRepository;
import com.mercury.backend.library.repository.LibraryCodeLinkRepository;
import com.mercury.backend.library.repository.LibraryHoursRepository;
import com.mercury.backend.library.repository.LibraryRepository;

import lombok.RequiredArgsConstructor;

import java.util.LinkedHashMap;
import com.mercury.backend.library.dto.LibraryMarkerResponse;
import com.mercury.backend.library.dto.LibraryMarkerResponse.MarkerLibrary;

/*
 * 도서관 조회 (읽기 전용): 상세(LIB-03), 목록(LIB-01), 지도 마커(LIB-02)
 * [7.1] 갈 수 있는 도서관(LIB-04), 소장 도서관의 '고른 시간에 열림' 계산(BOOK-05 배지)
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LibraryQueryService {

    static final int VISITABLE_NEAR_LIMIT = 5;      // [7.1] LIB-04 위치 허용이면 가까운 5곳
    static final int VISITABLE_MAX_DISTRICTS = 3;   // [7.1] LIB-04 구 최대 3개 (AI-04 ①)

    private final LibraryRepository libraryRepository;
    private final LibraryHoursRepository libraryHoursRepository;
    private final LibraryCodeLinkRepository libraryCodeLinkRepository;
    private final HolidayRepository holidayRepository;
    private final DistrictRepository districtRepository;
    private final OpenNowCalculator openNowCalculator;
    private final Clock clock;                       // TimeConfig가 넣어 주는 서울 시계

    /* 조건에 맞은 도서관 하나 + 계산해 둔 값 (이 클래스 안에서만 씀) */
    private record Found(Library library, List<LibraryHours> hours, Boolean openNow, Double distanceKm) {
    }

    /*
     * API-LIB-03 도서관 상세. 없거나 숨김이면 404 LIBRARY_NOT_FOUND
     * favorite = 로그인한 회원이 즐겨찾기했나 (비로그인이면 false). 컨트롤러가 FavoriteService에 물어보고 넘겨 줌 (5.7)
     */
    public LibraryDetailResponse getLibrary(Long id, boolean favorite) {
        Library library = getActiveLibrary(id);

        List<LibraryHours> hours = libraryHoursRepository.findByLibraryIdOrderByWeekdayAscPeriodAsc(id);

        LocalDateTime now = LocalDateTime.now(clock);
        boolean isHoliday = holidayRepository.existsById(now.toLocalDate());   // 오늘이 공휴일인가
        Boolean openNow = openNowCalculator.isOpen(library, hours, now, isHoliday);

        boolean holdingsAvailable = libraryCodeLinkRepository.existsByLibraryIdAndSourceInAndStatus(
                id, List.of(ExternalSource.D4L, ExternalSource.NLK), LinkStatus.CONFIRMED);

        return LibraryDetailResponse.of(library, hours, openNow, holdingsAvailable, favorite);
    }

    /* 숨김이 아닌 도서관 하나. 없으면 404 LIBRARY_NOT_FOUND (즐겨찾기 추가처럼 다른 패키지가 도서관을 찾을 때도 씀) */
    public Library getActiveLibrary(Long id) {
        return libraryRepository.findByIdAndActiveTrue(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.LIBRARY_NOT_FOUND));
    }

    /*
     * 도서관 몇 곳의 "지금 운영 중"·"오늘 운영시간" (5.7 즐겨찾기 목록용)
     * 돌려주는 값: 도서관 번호 → LibraryOpenInfo. 숨김 도서관은 계산 안 함(맵에 없음)
     * 운영 구간은 한 번의 쿼리로 같이 읽음 (도서관마다 읽으면 즐겨찾기 수만큼 쿼리가 나감)
     */
    public Map<Long, LibraryOpenInfo> getOpenInfo(List<Library> libraries) {
        List<Library> active = libraries.stream().filter(Library::isActive).toList();
        if (active.isEmpty()) {
            return Map.of();
        }
        List<Long> ids = active.stream().map(Library::getId).toList();
        Map<Long, List<LibraryHours>> hoursByLibrary = libraryHoursRepository
                .findByLibraryIdInOrderByWeekdayAscPeriodAsc(ids).stream()
                .collect(Collectors.groupingBy(h -> h.getLibrary().getId()));

        LocalDateTime now = LocalDateTime.now(clock);
        boolean isHoliday = holidayRepository.existsById(now.toLocalDate());
        int today = now.getDayOfWeek().getValue();

        Map<Long, LibraryOpenInfo> result = new HashMap<>();
        for (Library library : active) {
            List<LibraryHours> hours = hoursByLibrary.getOrDefault(library.getId(), List.of());
            Boolean openNow = openNowCalculator.isOpen(library, hours, now, isHoliday);
            String todayHours = library.isHoursParseOk() ? LibrarySummaryResponse.todayHours(hours, today) : null;
            result.put(library.getId(), new LibraryOpenInfo(openNow, todayHours));
        }
        return result;
    }

    /* API-LIB-01 조건으로 도서관 찾기 (페이지) */
    public PageResponse<LibrarySummaryResponse> searchLibraries(LibrarySearchCondition condition) {
        LibrarySearchFilter filter = LibrarySearchFilter.from(condition);
        LocalDateTime now = LocalDateTime.now(clock);
        List<Found> found = search(filter, now);

        int today = now.getDayOfWeek().getValue();
        int start = (int) Math.min((long) filter.page() * filter.size(), found.size());   // 이 페이지 첫 줄
        int end = Math.min(start + filter.size(), found.size());
        List<LibrarySummaryResponse> items = found.subList(start, end).stream()
                .map(f -> LibrarySummaryResponse.of(f.library(), f.hours(), f.openNow(), f.distanceKm(), today))
                .toList();
        return new PageResponse<>(items, filter.page(), filter.size(), found.size());
    }

    /* API-LIB-02 같은 조건의 지도 마커. 페이지 없이 전부, 좌표 없는 도서관은 빠짐, 같은 좌표는 한 묶음 */
    public List<LibraryMarkerResponse> getMarkers(LibrarySearchCondition condition) {
        LibrarySearchFilter filter = LibrarySearchFilter.from(condition);
        List<Found> found = search(filter, LocalDateTime.now(clock));

        // "37.5760726,126.9683689" → 그 좌표의 도서관들 (LinkedHashMap = 넣은 순서 유지)
        Map<String, List<Found>> byPoint = new LinkedHashMap<>();
        for (Found f : found) {
            Library library = f.library();
            if (library.getLat() == null || library.getLng() == null) {
                continue;
            }
            String point = library.getLat().toPlainString() + "," + library.getLng().toPlainString();
            byPoint.computeIfAbsent(point, k -> new ArrayList<>()).add(f);
        }

        List<LibraryMarkerResponse> markers = new ArrayList<>();
        for (List<Found> group : byPoint.values()) {
            Library first = group.getFirst().library();
            List<MarkerLibrary> libraries = group.stream()
                    .map(f -> new MarkerLibrary(f.library().getId(), f.library().getName(), f.openNow()))
                    .toList();
            markers.add(new LibraryMarkerResponse(first.getLat(), first.getLng(), libraries.size(), libraries));
        }
        return markers;
    }

    /*
     * [7.1] API-LIB-04 갈 수 있는 도서관 (마법사 4/5 요일·시간대 + 5/5 위치 또는 구)
     * 조건: 숨김 아님 + 운영(OPEN) + 대출 가능(LENDABLE, 국립 3곳 빠짐) + 운영시간 읽힘 + 고른 시간에 2시간 이상 열림
     * 위치(lat·lng)가 있으면 구는 안 보고 가까운 5곳(좌표 없는 도서관은 빠짐), 없으면 고른 구의 맞는 곳 전부(이름순)
     * 정보나루 비참여 작은도서관도 들어가요 (책 소장과 상관없는 목록이라서). 외부 API를 안 불러서 빨라요
     */
    public VisitableLibrariesResponse getVisitable(VisitableCondition c) {
        VisitTimeRule.Choice choice = VisitTimeRule.parse(c.days(), c.slots());     // 없거나 모르는 글자면 400
        boolean hasLocation = checkLocation(c.lat(), c.lng());
        List<String> districts = hasLocation ? List.of() : checkDistricts(c.districts());

        Map<Long, List<LibraryHours>> hoursByLibrary = libraryHoursRepository.findAll().stream()
                .collect(Collectors.groupingBy(h -> h.getLibrary().getId()));
        int today = LocalDateTime.now(clock).getDayOfWeek().getValue();

        List<VisitableLibrariesResponse.Item> items = new ArrayList<>();
        for (Library library : libraryRepository.findAllByActiveTrue()) {
            if (library.getLendingType() != LendingType.LENDABLE) {
                continue;
            }
            if (!hasLocation && !districts.contains(library.getDistrict().getCode())) {
                continue;
            }
            Double km = null;
            if (hasLocation) {
                if (library.getLat() == null || library.getLng() == null) {
                    continue;                                       // 좌표가 없으면 거리를 못 재서 뺌
                }
                km = GeoDistance.km(c.lat(), c.lng(), library.getLat().doubleValue(), library.getLng().doubleValue());
            }
            List<LibraryHours> hours = hoursByLibrary.getOrDefault(library.getId(), List.of());
            List<String> matched = matchedSlots(library, hours, choice);
            if (matched.isEmpty()) {
                continue;
            }
            items.add(new VisitableLibrariesResponse.Item(library.getId(), library.getName(),
                    library.getDistrict().getName(), km == null ? null : Math.round(km * 10) / 10.0, matched,
                    LibrarySummaryResponse.todayHours(hours, today)));
        }

        if (hasLocation) {
            items.sort(Comparator.comparing(VisitableLibrariesResponse.Item::distanceKm)
                    .thenComparing(VisitableLibrariesResponse.Item::name));
            return new VisitableLibrariesResponse(Basis.LOCATION,
                    items.subList(0, Math.min(VISITABLE_NEAR_LIMIT, items.size())));
        }
        items.sort(Comparator.comparing(VisitableLibrariesResponse.Item::name)
                .thenComparing(VisitableLibrariesResponse.Item::id));
        return new VisitableLibrariesResponse(Basis.DISTRICT, items);
    }

    /*
     * [7.1] BOOK-05 배지용: 도서관 몇 곳 → 고른 시간에 맞은 짝 (숨김·휴관중·운영시간 모름은 맵에 없음)
     * 소장 도서관 목록(HoldingService)이 "고른 시간에 열림"을 채울 때 불러요. 운영 구간은 한 번의 쿼리로
     */
    public Map<Long, List<String>> matchedSlots(List<Library> libraries, VisitTimeRule.Choice choice) {
        List<Library> active = libraries.stream().filter(Library::isActive).toList();
        if (active.isEmpty()) {
            return Map.of();
        }
        Map<Long, List<LibraryHours>> hoursByLibrary = libraryHoursRepository
                .findByLibraryIdInOrderByWeekdayAscPeriodAsc(active.stream().map(Library::getId).toList()).stream()
                .collect(Collectors.groupingBy(h -> h.getLibrary().getId()));
        Map<Long, List<String>> result = new HashMap<>();
        for (Library library : active) {
            if (library.getStatus() == LibraryStatus.OPEN && library.isHoursParseOk()) {
                result.put(library.getId(),
                        matchedSlots(library, hoursByLibrary.getOrDefault(library.getId(), List.of()), choice));
            }
        }
        return result;
    }

    /* 휴관중이거나 운영시간을 못 읽었으면 "못 감"(빈 목록), 아니면 VisitTimeRule로 */
    private static List<String> matchedSlots(Library library, List<LibraryHours> hours, VisitTimeRule.Choice choice) {
        if (library.getStatus() != LibraryStatus.OPEN || !library.isHoursParseOk()) {
            return List.of();
        }
        return VisitTimeRule.matchedSlots(hours, choice);
    }

    /* lat·lng는 둘 다 있거나 둘 다 없어야 해요. 하나만 오면 400 {field: lat} */
    private static boolean checkLocation(Double lat, Double lng) {
        if (lat == null && lng == null) {
            return false;
        }
        if (lat == null || lng == null || lat < -90 || lat > 90 || lng < -180 || lng > 180) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", "lat"));
        }
        return true;
    }

    /* 위치가 없으면 구가 꼭 있어야 해요: 1~3개, 다 있는 구 코드. 아니면 400 {field: districts} */
    private List<String> checkDistricts(List<String> districts) {
        List<String> codes = districts == null ? List.of()
                : districts.stream().map(String::strip).distinct().toList();
        if (codes.isEmpty() || codes.size() > VISITABLE_MAX_DISTRICTS
                || codes.stream().anyMatch(code -> !districtRepository.existsById(code))) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", "districts"));
        }
        return codes;
    }

    /*
     * 목록·마커가 같이 쓰는 찾기
     * 도서관이 1,338곳뿐이라 DB에서 전부 읽고 자바에서 거름 [제안]
     * → "지금 운영 중" 계산기(OpenNowCalculator)를 상세와 똑같이 쓸 수 있음
     */
    private List<Found> search(LibrarySearchFilter filter, LocalDateTime now) {
        if (filter.districtCode() != null && !districtRepository.existsById(filter.districtCode())) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", "district"));
        }

        boolean isHoliday = holidayRepository.existsById(now.toLocalDate());
        int today = now.getDayOfWeek().getValue();

        // 운영 구간 6,928줄을 한 번에 읽어서 도서관 번호별로 나눠 둠 (도서관마다 쿼리하면 1,338번 나감)
        Map<Long, List<LibraryHours>> hoursByLibrary = libraryHoursRepository.findAll().stream()
                .collect(Collectors.groupingBy(h -> h.getLibrary().getId()));

        List<Found> found = new ArrayList<>();
        for (Library library : libraryRepository.findAllByActiveTrue()) {
            List<LibraryHours> hours = hoursByLibrary.getOrDefault(library.getId(), List.of());
            Boolean openNow = openNowCalculator.isOpen(library, hours, now, isHoliday);
            Double distanceKm = distanceKm(filter, library);
            if (filter.matches(library, hours, openNow, distanceKm, today, isHoliday)) {
                found.add(new Found(library, hours, openNow, distanceKm));
            }
        }

        found.sort(comparator(filter.sort()));
        return found;
    }

    /* 내 위치와 도서관 좌표가 둘 다 있을 때만 거리 */
    private static Double distanceKm(LibrarySearchFilter filter, Library library) {
        if (!filter.hasLocation() || library.getLat() == null || library.getLng() == null) {
            return null;
        }
        return GeoDistance.km(filter.lat(), filter.lng(),
                library.getLat().doubleValue(), library.getLng().doubleValue());
    }

    /*
     * [12/2 멘토링 8] 먼저 운영 상태 순서(openRank) → 그다음 NAME 이름 가나다순 / DISTANCE 가까운 순
     * (좌표 없는 도서관은 맨 뒤). 같으면 번호 순
     * 전에는 이름순만이라 "강남구"처럼 이름이 앞쪽인 휴관 중 도서관이 맨 위에 몰려 보였음
     */
    private static Comparator<Found> comparator(Sort sort) {
        Comparator<Found> byRank = Comparator.comparingInt((Found f) -> openRank(f.library(), f.openNow()));
        Comparator<Found> byName = Comparator.comparing((Found f) -> f.library().getName())
                .thenComparing(f -> f.library().getId());
        if (sort == Sort.DISTANCE) {
            return byRank.thenComparing(Found::distanceKm, Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparing(byName);
        }
        return byRank.thenComparing(byName);
    }

    /*
     * [12/2 멘토링 8] 목록에서 위에 올 순서 (숫자가 작을수록 위)
     *   0 지금 운영 중 → 1 지금은 닫힘(오늘 휴관·운영 전·끝남) → 2 운영시간 모름 → 3 휴관 중(CLOSED_TEMP, 맨 아래)
     * 휴관 중은 빼지 않고 맨 아래로: 이름으로 찾는 사람은 "휴관 중"이라는 걸 알아야 해서
     */
    static int openRank(Library library, Boolean openNow) {
        if (library.getStatus() == LibraryStatus.CLOSED_TEMP) {
            return 3;
        }
        if (openNow == null) {
            return 2;
        }
        return openNow ? 0 : 1;
    }
}