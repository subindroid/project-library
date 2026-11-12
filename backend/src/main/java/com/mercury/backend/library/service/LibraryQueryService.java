package com.mercury.backend.library.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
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
import com.mercury.backend.library.dto.LibraryDetailResponse;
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

/* 도서관 조회 (읽기 전용): 상세(LIB-03), 목록(LIB-01), 지도 마커(LIB-02) */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LibraryQueryService {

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

    /* API-LIB-03 도서관 상세. 없거나 숨김이면 404 LIBRARY_NOT_FOUND */
    public LibraryDetailResponse getLibrary(Long id) {
        Library library = libraryRepository.findByIdAndActiveTrue(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.LIBRARY_NOT_FOUND));

        List<LibraryHours> hours = libraryHoursRepository.findByLibraryIdOrderByWeekdayAscPeriodAsc(id);

        LocalDateTime now = LocalDateTime.now(clock);
        boolean isHoliday = holidayRepository.existsById(now.toLocalDate());   // 오늘이 공휴일인가
        Boolean openNow = openNowCalculator.isOpen(library, hours, now, isHoliday);

        boolean holdingsAvailable = libraryCodeLinkRepository.existsByLibraryIdAndSourceInAndStatus(
                id, List.of(ExternalSource.D4L, ExternalSource.NLK), LinkStatus.CONFIRMED);

        return LibraryDetailResponse.of(library, hours, openNow, holdingsAvailable);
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

    /* NAME = 이름 가나다순, DISTANCE = 가까운 순(좌표 없는 도서관은 맨 뒤). 같으면 번호 순 */
    private static Comparator<Found> comparator(Sort sort) {
        Comparator<Found> byName = Comparator.comparing((Found f) -> f.library().getName())
                .thenComparing(f -> f.library().getId());
        if (sort == Sort.DISTANCE) {
            return Comparator.comparing(Found::distanceKm, Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparing(byName);
        }
        return byName;
    }
}