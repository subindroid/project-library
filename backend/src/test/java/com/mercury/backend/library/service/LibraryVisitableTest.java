package com.mercury.backend.library.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.lang.reflect.Constructor;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.mercury.backend.global.config.TimeConfig;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.library.domain.District;
import com.mercury.backend.library.domain.LendingType;
import com.mercury.backend.library.domain.Library;
import com.mercury.backend.library.domain.LibraryHours;
import com.mercury.backend.library.domain.LibraryStatus;
import com.mercury.backend.library.dto.VisitableCondition;
import com.mercury.backend.library.dto.VisitableLibrariesResponse;
import com.mercury.backend.library.dto.VisitableLibrariesResponse.Basis;
import com.mercury.backend.library.repository.DistrictRepository;
import com.mercury.backend.library.repository.HolidayRepository;
import com.mercury.backend.library.repository.LibraryCodeLinkRepository;
import com.mercury.backend.library.repository.LibraryHoursRepository;
import com.mercury.backend.library.repository.LibraryRepository;

/* [7.1] API-LIB-04 갈 수 있는 도서관 (저장소는 가짜, 시계는 2026-11-25 수요일 10시) */
class LibraryVisitableTest {

    private final District jongno = district("0017", "종로구");
    private final District mapo = district("0011", "마포구");
    private final List<Library> libraries = new ArrayList<>();
    private final List<LibraryHours> hours = new ArrayList<>();
    private LibraryQueryService service;

    @BeforeEach
    void setUp() {
        // 정독(종로, 평일 저녁 OK), 마포중앙(마포, 평일 저녁 OK), 아현(마포, 18시 마감), 국립(관내 열람만), 휴관중, 운영시간 모름
        add(1L, "정독도서관", jongno, "37.5815", "126.9835", LendingType.LENDABLE, LibraryStatus.OPEN, true, "22:00");
        add(2L, "마포중앙도서관", mapo, "37.5635", "126.9084", LendingType.LENDABLE, LibraryStatus.OPEN, true, "22:00");
        add(3L, "아현도서관", mapo, "37.5550", "126.9560", LendingType.LENDABLE, LibraryStatus.OPEN, true, "18:00");
        add(4L, "국립중앙도서관", jongno, "37.4980", "127.0020", LendingType.IN_LIBRARY_ONLY, LibraryStatus.OPEN, true, "22:00");
        add(5L, "가나다도서관", mapo, "37.5600", "126.9100", LendingType.LENDABLE, LibraryStatus.CLOSED_TEMP, true, "22:00");
        add(6L, "나무작은도서관", mapo, null, null, LendingType.LENDABLE, LibraryStatus.OPEN, false, "22:00");

        LibraryRepository libraryRepository = mock(LibraryRepository.class);
        LibraryHoursRepository hoursRepository = mock(LibraryHoursRepository.class);
        DistrictRepository districtRepository = mock(DistrictRepository.class);
        when(libraryRepository.findAllByActiveTrue()).thenReturn(libraries);
        when(hoursRepository.findAll()).thenReturn(hours);
        when(hoursRepository.findByLibraryIdInOrderByWeekdayAscPeriodAsc(anyCollection())).thenReturn(hours);
        when(districtRepository.existsById(anyString())).thenAnswer(inv -> Set.of("0011", "0017").contains(inv.getArgument(0)));
        Clock clock = Clock.fixed(ZonedDateTime.of(2026, 11, 25, 10, 0, 0, 0, TimeConfig.SEOUL).toInstant(), TimeConfig.SEOUL);
        service = new LibraryQueryService(libraryRepository, hoursRepository, mock(LibraryCodeLinkRepository.class),
                mock(HolidayRepository.class), districtRepository, new OpenNowCalculator(), clock);
    }

    @Test
    void 구를_고르면_그_구의_맞는_곳_전부_이름순() {
        VisitableLibrariesResponse r = service.getVisitable(
                new VisitableCondition(List.of("WEEKDAY"), List.of("EVENING"), null, null, List.of("0011")));
        assertThat(r.basis()).isEqualTo(Basis.DISTRICT);
        assertThat(r.libraries()).extracting("name").containsExactly("마포중앙도서관");   // 아현 18시 마감·휴관중·모름 빠짐
        assertThat(r.libraries().get(0).matchedSlots()).containsExactly("WEEKDAY_EVENING");
        assertThat(r.libraries().get(0).todayHours()).isEqualTo("09:00~22:00");          // 수요일
        assertThat(r.libraries().get(0).distanceKm()).isNull();
    }

    @Test
    void 위치가_있으면_구는_안_보고_가까운_순_국립은_빠짐() {
        VisitableLibrariesResponse r = service.getVisitable(new VisitableCondition(List.of("WEEKDAY", "SAT"),
                List.of("MORNING", "EVENING"), 37.5700, 126.9800, List.of("0011")));
        assertThat(r.basis()).isEqualTo(Basis.LOCATION);
        assertThat(r.libraries()).extracting("name").containsExactly("정독도서관", "아현도서관", "마포중앙도서관");
        assertThat(r.libraries().get(0).distanceKm()).isEqualTo(1.3);   // 소수 첫째 자리
        assertThat(r.libraries().get(1).matchedSlots()).containsExactly("WEEKDAY_MORNING", "SAT_MORNING");  // 18시 마감 → 저녁 없음
    }

    @Test
    void 가까운_곳은_5곳까지만() {
        for (long id = 10; id < 16; id++) {
            add(id, "도서관" + id, mapo, "37.56", "126.91", LendingType.LENDABLE, LibraryStatus.OPEN, true, "22:00");
        }
        VisitableLibrariesResponse r = service.getVisitable(
                new VisitableCondition(List.of("SUN"), List.of("AFTERNOON"), 37.56, 126.91, null));
        assertThat(r.libraries()).hasSize(5);
    }

    @Test
    void 잘못된_요청은_400() {
        assertField(new VisitableCondition(null, List.of("EVENING"), null, null, List.of("0011")), "days");
        assertField(new VisitableCondition(List.of("SAT"), List.of("EVENING"), null, null, null), "districts");
        assertField(new VisitableCondition(List.of("SAT"), List.of("EVENING"), null, null,
                List.of("0011", "0017", "0001", "0002")), "districts");
        assertField(new VisitableCondition(List.of("SAT"), List.of("EVENING"), null, null, List.of("9999")), "districts");
        assertField(new VisitableCondition(List.of("SAT"), List.of("EVENING"), 37.5, null, null), "lat");
    }

    @Test
    void 소장_배지용_맞은_짝은_휴관중과_모름을_빼고() {
        Map<Long, List<String>> m = service.matchedSlots(libraries,
                VisitTimeRule.parse(List.of("WEEKDAY"), List.of("EVENING")));
        assertThat(m.get(1L)).containsExactly("WEEKDAY_EVENING");
        assertThat(m.get(3L)).isEmpty();                     // 열려 있지만 저녁엔 못 감
        assertThat(m).doesNotContainKeys(5L, 6L);            // 휴관중·운영시간 모름 → 맵에 없음 (배지 null)
    }

    private void assertField(VisitableCondition c, String field) {
        assertThatThrownBy(() -> service.getVisitable(c)).isInstanceOfSatisfying(BusinessException.class,
                e -> assertThat(e.getDetail()).isEqualTo(Map.of("field", field)));
    }

    /* 도서관 하나 + 월~토 09:00~close 운영 구간 */
    private void add(Long id, String name, District district, String lat, String lng, LendingType lending,
            LibraryStatus status, boolean parseOk, String close) {
        Library l = newInstance(Library.class);
        ReflectionTestUtils.setField(l, "id", id);
        ReflectionTestUtils.setField(l, "name", name);
        ReflectionTestUtils.setField(l, "district", district);
        ReflectionTestUtils.setField(l, "lat", lat == null ? null : new BigDecimal(lat));
        ReflectionTestUtils.setField(l, "lng", lng == null ? null : new BigDecimal(lng));
        ReflectionTestUtils.setField(l, "lendingType", lending);
        ReflectionTestUtils.setField(l, "status", status);
        ReflectionTestUtils.setField(l, "hoursParseOk", parseOk);
        libraries.add(l);
        for (int day = 1; day <= 7; day++) {
            hours.add(new LibraryHours(l, day, 1, LocalTime.of(9, 0), LocalTime.parse(close)));
        }
    }

    private static District district(String code, String name) {
        District d = newInstance(District.class);
        ReflectionTestUtils.setField(d, "code", code);
        ReflectionTestUtils.setField(d, "name", name);
        return d;
    }

    private static <T> T newInstance(Class<T> type) {
        try {
            Constructor<T> c = type.getDeclaredConstructor();
            c.setAccessible(true);
            return c.newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
