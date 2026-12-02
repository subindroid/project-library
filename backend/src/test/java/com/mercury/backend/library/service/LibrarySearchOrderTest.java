package com.mercury.backend.library.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.mercury.backend.global.config.TimeConfig;
import com.mercury.backend.library.domain.Library;
import com.mercury.backend.library.domain.LibraryHours;
import com.mercury.backend.library.domain.LibraryStatus;
import com.mercury.backend.library.dto.LibrarySearchCondition;
import com.mercury.backend.library.dto.LibrarySummaryResponse;
import com.mercury.backend.library.repository.DistrictRepository;
import com.mercury.backend.library.repository.HolidayRepository;
import com.mercury.backend.library.repository.LibraryCodeLinkRepository;
import com.mercury.backend.library.repository.LibraryHoursRepository;
import com.mercury.backend.library.repository.LibraryRepository;

/*
 * [12/2 멘토링 8] 도서관 찾기(LIB-01) 순서: 운영 중 → 지금 닫힘 → 운영시간 모름 → 휴관 중(맨 아래)
 * 저장소는 가짜, 시계는 2026-12-02 수요일 14시 (서울)
 */
class LibrarySearchOrderTest {

    private final List<Library> libraries = new ArrayList<>();
    private final List<LibraryHours> hours = new ArrayList<>();
    private LibraryQueryService service;

    @BeforeEach
    void setUp() {
        // 이름 가나다순으로는 가 → 나 → 다 → 라 → 마 지만, 운영 상태가 먼저
        add(1L, "가람도서관", LibraryStatus.CLOSED_TEMP, true, "18:00", "37.5640");     // 휴관 중
        add(2L, "나래도서관", LibraryStatus.OPEN, false, "18:00", "37.5650");           // 운영시간 모름
        add(3L, "다솜도서관", LibraryStatus.OPEN, true, "12:00", "37.5660");            // 12시에 닫음 → 지금 닫힘
        add(4L, "라온도서관", LibraryStatus.OPEN, true, "18:00", "37.5700");            // 운영 중 (조금 멂)
        add(5L, "마루도서관", LibraryStatus.OPEN, true, "18:00", "37.5636");            // 운영 중 (가까움)

        LibraryRepository libraryRepository = mock(LibraryRepository.class);
        LibraryHoursRepository hoursRepository = mock(LibraryHoursRepository.class);
        DistrictRepository districtRepository = mock(DistrictRepository.class);
        when(libraryRepository.findAllByActiveTrue()).thenReturn(libraries);
        when(hoursRepository.findAll()).thenReturn(hours);
        when(districtRepository.existsById(anyString())).thenReturn(true);
        Clock clock = Clock.fixed(ZonedDateTime.of(2026, 12, 2, 14, 0, 0, 0, TimeConfig.SEOUL).toInstant(),
                TimeConfig.SEOUL);
        service = new LibraryQueryService(libraryRepository, hoursRepository, mock(LibraryCodeLinkRepository.class),
                mock(HolidayRepository.class), districtRepository, new OpenNowCalculator(), clock);
    }

    @Test
    void 위치가_없으면_운영_상태_순서_다음에_이름순() {
        assertThat(names(condition(null, null))).containsExactly(
                "라온도서관", "마루도서관",       // 0 운영 중 (이름순)
                "다솜도서관",                     // 1 지금 닫힘
                "나래도서관",                     // 2 운영시간 모름
                "가람도서관");                    // 3 휴관 중은 맨 아래
    }

    @Test
    void 위치가_있으면_운영_상태_순서_다음에_가까운_순() {
        assertThat(names(condition(37.5635, 126.9084))).containsExactly(
                "마루도서관", "라온도서관",       // 0 운영 중 (가까운 순)
                "다솜도서관", "나래도서관", "가람도서관");
    }

    @Test
    void 순서_숫자_규칙() {
        Library open = libraries.get(4);
        Library closedTemp = libraries.get(0);
        assertThat(LibraryQueryService.openRank(open, true)).isZero();
        assertThat(LibraryQueryService.openRank(open, false)).isEqualTo(1);
        assertThat(LibraryQueryService.openRank(open, null)).isEqualTo(2);
        assertThat(LibraryQueryService.openRank(closedTemp, false)).isEqualTo(3);   // 휴관 중은 늘 맨 아래
    }

    private List<String> names(LibrarySearchCondition c) {
        return service.searchLibraries(c).items().stream().map(LibrarySummaryResponse::name).toList();
    }

    private static LibrarySearchCondition condition(Double lat, Double lng) {
        return new LibrarySearchCondition(null, null, null, null, null, null, null, lat, lng, null, null, null, null);
    }

    private void add(Long id, String name, LibraryStatus status, boolean parseOk, String close, String lat) {
        Library l = LibraryFixtures.library(id, name);
        ReflectionTestUtils.setField(l, "status", status);
        ReflectionTestUtils.setField(l, "hoursParseOk", parseOk);
        ReflectionTestUtils.setField(l, "lat", new BigDecimal(lat));
        libraries.add(l);
        for (int day = 1; day <= 7; day++) {
            hours.add(new LibraryHours(l, day, 1, LocalTime.of(9, 0), LocalTime.parse(close)));
        }
    }
}
