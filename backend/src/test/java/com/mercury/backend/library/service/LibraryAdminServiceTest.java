package com.mercury.backend.library.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.library.domain.Library;
import com.mercury.backend.library.domain.LibraryStatus;
import com.mercury.backend.library.domain.LibraryType;
import com.mercury.backend.library.dto.LibraryAdminView;
import com.mercury.backend.library.dto.LibraryEditRequest;
import com.mercury.backend.library.repository.DistrictRepository;
import com.mercury.backend.library.repository.LibraryCodeLinkRepository;
import com.mercury.backend.library.repository.LibraryHoursRepository;
import com.mercury.backend.library.repository.LibraryRepository;

/*
 * [8.2] API-ADM-05·06·08 관리자 도서관 조회·수정
 * 가짜는 저장소(인터페이스) 4개만
 */
class LibraryAdminServiceTest {

    private static final Long ADMIN = 1L;

    private final LibraryRepository libraryRepository = mock(LibraryRepository.class);
    private final LibraryHoursRepository hoursRepository = mock(LibraryHoursRepository.class);
    private final LibraryCodeLinkRepository codeLinkRepository = mock(LibraryCodeLinkRepository.class);
    private final DistrictRepository districtRepository = mock(DistrictRepository.class);
    private final LibraryAdminService service = new LibraryAdminService(libraryRepository, hoursRepository,
            codeLinkRepository, districtRepository);

    private Library saved(Long id) {
        Library l = LibraryFixtures.library(id, "마포중앙도서관");
        when(libraryRepository.findWithDistrictById(id)).thenReturn(Optional.of(l));
        when(hoursRepository.findByLibraryIdOrderByWeekdayAscPeriodAsc(id)).thenReturn(List.of());
        when(codeLinkRepository.findAllByLibraryIdOrderByIdAsc(id)).thenReturn(List.of());
        return l;
    }

    /* 칸 12개 중 필요한 것만 채우는 도우미 */
    private static LibraryEditRequest edit(Map<String, Object> v) {
        return new LibraryEditRequest((String) v.get("name"), (LibraryType) v.get("libraryType"),
                (String) v.get("districtCode"), (String) v.get("address"), (String) v.get("phone"),
                (String) v.get("homepageUrl"), (BigDecimal) v.get("lat"), (BigDecimal) v.get("lng"),
                (LibraryStatus) v.get("status"), null, (String) v.get("notice"), (Boolean) v.get("active"));
    }

    // ---- 목록 (ADM-05) ----

    @Test
    void 빈_검색어는_조건_없음으로_보낸다() {
        when(libraryRepository.adminSearch(any(), any(), any(), any(), anyBoolean(), any()))
                .thenReturn(new PageImpl<>(List.of()));

        service.search("   ", "", null, null, true, 0, 20);

        verify(libraryRepository).adminSearch(isNull(), isNull(), isNull(), isNull(), eq(true), any());
    }

    @Test
    void 검색어_앞뒤_공백은_뺀다() {
        when(libraryRepository.adminSearch(any(), any(), any(), any(), anyBoolean(), any()))
                .thenReturn(new PageImpl<>(List.of()));

        service.search(" 마포 ", "0011", LibraryType.SMALL, false, false, 0, 20);

        verify(libraryRepository).adminSearch(eq("마포"), eq("0011"), eq(LibraryType.SMALL), eq(false), eq(false), any());
    }

    @Test
    void 페이지_크기가_범위_밖이면_400() {
        assertThatThrownBy(() -> service.search(null, null, null, null, false, 0, 101))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.search(null, null, null, null, false, -1, 20))
                .isInstanceOf(BusinessException.class);
    }

    // ---- 상세 (ADM-06) ----

    @Test
    void 없는_도서관은_404() {
        when(libraryRepository.findWithDistrictById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.detail(9L))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.LIBRARY_NOT_FOUND);
    }

    @Test
    void 숨긴_도서관도_상세가_열린다() {
        Library l = saved(3L);
        l.editByAdmin(null, null, null, null, null, null, null, null, null, null, null, false, ADMIN);

        LibraryAdminView view = service.detail(3L);

        assertThat(view.library().isActive()).isFalse();
    }

    // ---- 수정 (ADM-08) ----

    @Test
    void 보낸_칸만_바뀌고_고친_관리자가_남는다() {
        Library l = saved(3L);

        service.update(3L, edit(Map.of("phone", "02-441-5411")), ADMIN);

        assertThat(l.getPhone()).isEqualTo("02-441-5411");
        assertThat(l.getName()).isEqualTo("마포중앙도서관");    // 안 보낸 칸은 그대로
        assertThat(l.getUpdatedBy()).isEqualTo(ADMIN);
    }

    @Test
    void 빈_글자를_보내면_홈페이지가_지워진다() {
        Library l = saved(3L);

        service.update(3L, edit(Map.of("homepageUrl", "")), ADMIN);

        assertThat(l.getHomepageUrl()).isNull();
    }

    @Test
    void 이름은_빈_글자로_못_바꾼다() {
        saved(3L);

        assertThatThrownBy(() -> service.update(3L, edit(Map.of("name", " ")), ADMIN))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getDetail())
                .isEqualTo(Map.of("field", "name"));
    }

    @Test
    void 숨기기와_보이기() {
        Library l = saved(3L);

        service.update(3L, edit(Map.of("active", false)), ADMIN);
        assertThat(l.isActive()).isFalse();

        service.update(3L, edit(Map.of("active", true)), ADMIN);
        assertThat(l.isActive()).isTrue();
    }

    @Test
    void 좌표는_둘_다_보내야_한다() {
        saved(3L);

        assertThatThrownBy(() -> service.update(3L, edit(Map.of("lat", new BigDecimal("37.5"))), ADMIN))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getDetail())
                .isEqualTo(Map.of("field", "lng"));
    }

    @Test
    void 서울_밖_좌표는_400() {
        saved(3L);

        // 부산 (35.1, 129.0)
        assertThatThrownBy(() -> service.update(3L,
                edit(Map.of("lat", new BigDecimal("35.1"), "lng", new BigDecimal("129.0"))), ADMIN))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getDetail())
                .isEqualTo(Map.of("field", "lat"));
    }

    @Test
    void 좌표_범위_끝값은_통과() {
        Library l = saved(3L);

        service.update(3L, edit(Map.of("lat", new BigDecimal("37.75"), "lng", new BigDecimal("126.70"))), ADMIN);

        assertThat(l.getLat()).isEqualByComparingTo("37.75");
    }

    @Test
    void 없는_구_코드는_400() {
        saved(3L);
        when(districtRepository.findById("9999")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(3L, edit(Map.of("districtCode", "9999")), ADMIN))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getDetail())
                .isEqualTo(Map.of("field", "districtCode"));
    }

    @Test
    void 구를_바꿀_수_있다() {
        Library l = saved(3L);
        when(districtRepository.findById("0017")).thenReturn(Optional.of(LibraryFixtures.district("0017", "종로구")));

        service.update(3L, edit(Map.of("districtCode", "0017")), ADMIN);

        assertThat(l.getDistrict().getName()).isEqualTo("종로구");
    }
}
