package com.mercury.backend.library.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.library.domain.LendingType;
import com.mercury.backend.library.domain.Library;
import com.mercury.backend.library.domain.LibraryHours;
import com.mercury.backend.library.domain.LibrarySource;
import com.mercury.backend.library.domain.LibraryType;
import com.mercury.backend.library.dto.LibraryAdminView;
import com.mercury.backend.library.dto.LibraryCreateRequest;
import com.mercury.backend.library.dto.LibraryHoursRequest;
import com.mercury.backend.library.dto.LibraryHoursRequest.Day;
import com.mercury.backend.library.dto.LibraryHoursRequest.Period;
import com.mercury.backend.library.repository.DistrictRepository;
import com.mercury.backend.library.repository.LibraryCodeLinkRepository;
import com.mercury.backend.library.repository.LibraryHoursRepository;
import com.mercury.backend.library.repository.LibraryRepository;

/* [8.2] API-ADM-07 직접 추가, ADM-09 운영시간 직접 입력 (가짜는 저장소 4개만) */
class LibraryAdminCreateHoursTest {

    private static final Long ADMIN = 1L;

    private final LibraryRepository libraryRepository = mock(LibraryRepository.class);
    private final LibraryHoursRepository hoursRepository = mock(LibraryHoursRepository.class);
    private final LibraryCodeLinkRepository codeLinkRepository = mock(LibraryCodeLinkRepository.class);
    private final DistrictRepository districtRepository = mock(DistrictRepository.class);
    private final LibraryAdminService service = new LibraryAdminService(libraryRepository, hoursRepository,
            codeLinkRepository, districtRepository);

    private static LibraryCreateRequest create(BigDecimal lat, BigDecimal lng) {
        return new LibraryCreateRequest(" 새솔작은도서관 ", LibraryType.SMALL, "0011", "서울특별시 마포구 새솔로 1",
                "", null, lat, lng, null, null);
    }

    @Test
    void 직접_추가하면_MANUAL_출처로_저장된다() {
        when(districtRepository.findById("0011")).thenReturn(Optional.of(LibraryFixtures.district("0011", "마포구")));

        LibraryAdminView view = service.create(create(new BigDecimal("37.55"), new BigDecimal("126.91")), ADMIN);

        Library l = view.library();
        assertThat(l.getSource()).isEqualTo(LibrarySource.MANUAL);
        assertThat(l.getName()).isEqualTo("새솔작은도서관");          // 앞뒤 공백 뺌
        assertThat(l.getPhone()).isNull();                          // "" → null
        assertThat(l.getLendingType()).isEqualTo(LendingType.LENDABLE);
        assertThat(l.isActive()).isTrue();
        assertThat(l.isHoursParseOk()).isFalse();                   // 운영시간은 아직
        assertThat(l.getUpdatedBy()).isEqualTo(ADMIN);
        verify(libraryRepository).saveAndFlush(l);
    }

    @Test
    void 좌표_없이도_추가된다() {
        when(districtRepository.findById("0011")).thenReturn(Optional.of(LibraryFixtures.district("0011", "마포구")));

        LibraryAdminView view = service.create(create(null, null), ADMIN);

        assertThat(view.library().getLat()).isNull();
    }

    @Test
    void 서울_밖_좌표로는_추가_안_된다() {
        assertThatThrownBy(() -> service.create(create(new BigDecimal("35.1"), new BigDecimal("129.0")), ADMIN))
                .isInstanceOf(BusinessException.class);
        verify(libraryRepository, never()).saveAndFlush(any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void 운영시간을_넣으면_직접입력_표시와_새_구간이_생긴다() {
        Library l = LibraryFixtures.library(3L, "마포중앙도서관");
        when(libraryRepository.findWithDistrictById(3L)).thenReturn(Optional.of(l));
        List<LibraryHours> old = List.of(new LibraryHours(l, 1, 1, LocalTime.of(10, 0), LocalTime.of(17, 0)));
        when(hoursRepository.findByLibraryIdOrderByWeekdayAscPeriodAsc(3L)).thenReturn(old);

        LibraryHoursRequest req = new LibraryHoursRequest(
                List.of(new Day("MON", List.of(new Period("09:00", "12:00"), new Period("13:00", "18:00")))),
                List.of("SUN"), true, "2,4:MON");
        service.replaceHours(3L, req, ADMIN);

        assertThat(l.isHoursManual()).isTrue();
        assertThat(l.isHoursParseOk()).isTrue();
        assertThat(l.getClosedWeekdays()).isEqualTo("SUN");
        assertThat(l.getClosedOnHoliday()).isTrue();
        assertThat(l.getClosedNthRule()).isEqualTo("2,4:MON");
        verify(hoursRepository).deleteAllInBatch(old);                       // 옛 구간 지움
        ArgumentCaptor<List<LibraryHours>> saved = ArgumentCaptor.forClass(List.class);
        verify(hoursRepository).saveAll(saved.capture());
        assertThat(saved.getValue()).hasSize(2);
        assertThat(saved.getValue().get(1).getPeriod()).isEqualTo(2);
    }

    @Test
    void 운영시간이_틀리면_아무것도_안_바뀐다() {
        Library l = LibraryFixtures.library(3L, "마포중앙도서관");
        when(libraryRepository.findWithDistrictById(3L)).thenReturn(Optional.of(l));

        LibraryHoursRequest bad = new LibraryHoursRequest(
                List.of(new Day("MON", List.of(new Period("18:00", "09:00")))), null, null, null);

        assertThatThrownBy(() -> service.replaceHours(3L, bad, ADMIN)).isInstanceOf(BusinessException.class);
        assertThat(l.isHoursManual()).isFalse();
        verify(hoursRepository, never()).saveAll(any());
    }
}
