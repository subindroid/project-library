package com.mercury.backend.library.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.library.domain.District;
import com.mercury.backend.library.domain.Library;
import com.mercury.backend.library.domain.LibraryHours;
import com.mercury.backend.library.domain.LibraryStatus;
import com.mercury.backend.library.domain.LibraryType;
import com.mercury.backend.library.dto.HoursData;
import com.mercury.backend.library.dto.LibraryAdminView;
import com.mercury.backend.library.dto.LibraryCreateRequest;
import com.mercury.backend.library.dto.LibraryEditRequest;
import com.mercury.backend.library.dto.LibraryHoursRequest;
import com.mercury.backend.library.repository.DistrictRepository;
import com.mercury.backend.library.repository.LibraryCodeLinkRepository;
import com.mercury.backend.library.repository.LibraryHoursRepository;
import com.mercury.backend.library.repository.LibraryRepository;

import lombok.RequiredArgsConstructor;

/*
 * [8.2] 관리자 도서관 관리 A2 (API-ADM-05·06·08, 3단계에서 07·09)
 * library 표들은 library 패키지만 만짐 → admin 컨트롤러는 이 서비스를 불러요 (패키지 개편안 2장)
 * 사용자 화면용 LibraryQueryService와 다른 점: 숨긴 도서관(active = FALSE)도 보이고, 고칠 수 있어요
 */
@Service
@RequiredArgsConstructor
public class LibraryAdminService {

    static final int MAX_SIZE = 100;   // 한 번에 최대 100곳 (회원 목록과 같은 규칙)

    // 서울 범위 (schema.sql chk_library_lat·chk_library_lng 와 같은 숫자). 밖이면 DB가 거절하니까 먼저 400으로
    static final BigDecimal LAT_MIN = new BigDecimal("37.40");
    static final BigDecimal LAT_MAX = new BigDecimal("37.75");
    static final BigDecimal LNG_MIN = new BigDecimal("126.70");
    static final BigDecimal LNG_MAX = new BigDecimal("127.30");

    private final LibraryRepository libraryRepository;
    private final LibraryHoursRepository hoursRepository;
    private final LibraryCodeLinkRepository codeLinkRepository;
    private final DistrictRepository districtRepository;

    /* API-ADM-05 목록·검색. 조건은 전부 없어도 됨 */
    @Transactional(readOnly = true)
    public Page<Library> search(String keyword, String districtCode, LibraryType type, Boolean active,
            boolean parseFail, int page, int size) {
        if (page < 0) {
            throw invalid("page");
        }
        if (size < 1 || size > MAX_SIZE) {
            throw invalid("size");
        }
        String trimmed = (keyword == null || keyword.isBlank()) ? null : keyword.strip();   // 빈 칸 = 조건 없음
        if (trimmed != null && trimmed.length() > 50) {
            throw invalid("keyword");
        }
        String district = (districtCode == null || districtCode.isBlank()) ? null : districtCode.strip();
        return libraryRepository.adminSearch(trimmed, district, type, active, parseFail, PageRequest.of(page, size));
    }

    /* API-ADM-06 상세 (원문·운영 구간·연결 코드). 숨긴 도서관도 열림. 없으면 404 */
    @Transactional(readOnly = true)
    public LibraryAdminView detail(Long id) {
        return view(find(id));
    }

    /* API-ADM-08 수정·숨김/보이기. 보낸 칸만 바뀌고 updated_by = 관리자 */
    @Transactional
    public LibraryAdminView update(Long id, LibraryEditRequest req, Long adminId) {
        Library library = find(id);
        if (req.name() != null && req.name().isBlank()) {
            throw invalid("name");                                   // 이름은 지울 수 없음 (NOT NULL)
        }
        if (req.address() != null && req.address().isBlank()) {
            throw invalid("address");
        }
        checkCoordinates(req.lat(), req.lng(), false);
        District district = req.districtCode() == null ? null : findDistrict(req.districtCode());
        library.editByAdmin(strip(req.name()), req.libraryType(), district, strip(req.address()), req.phone(),
                req.homepageUrl(), req.lat(), req.lng(), req.status(), req.lendingType(), req.notice(),
                req.active(), adminId);
        libraryRepository.flush();   // UPDATE를 지금 보내서 updated_at이 새 값이 되게 (응답에 씀)
        return view(library);
    }

    /* [3단계] API-ADM-07 직접 추가 (source = MANUAL). 새 번호는 1340부터 (schema.sql AUTO_INCREMENT) */
    @Transactional
    public LibraryAdminView create(LibraryCreateRequest req, Long adminId) {
        checkCoordinates(req.lat(), req.lng(), false);
        District district = findDistrict(req.districtCode());
        Library library = Library.createManual(req.name().strip(), req.libraryType(), district,
                req.address().strip(), req.phone(), req.homepageUrl(), req.lat(), req.lng(), req.lendingType(),
                req.notice(), adminId);
        libraryRepository.saveAndFlush(library);   // INSERT를 지금 보내서 id·created_at이 채워지게
        return view(library);
    }

    /*
     * [3단계] API-ADM-09 운영시간·휴관일 직접 입력 (통째로 바꾸기)
     * 1) 검사(ManualHoursRule) → 2) 도서관 칸(hours_manual 등) → 3) library_hours 지우고 새로 넣기
     * deleteAllInBatch = DELETE를 바로 보냄 (5.2b replaceHours와 같은 이유: UQ(library_id, weekday, period) 중복 방지)
     */
    @Transactional
    public LibraryAdminView replaceHours(Long id, LibraryHoursRequest req, Long adminId) {
        Library library = find(id);
        List<HoursData> hours = ManualHoursRule.toHours(req.hours());
        String closedWeekdays = ManualHoursRule.closedWeekdays(req.closedWeekdays(), hours);
        String nthRule = ManualHoursRule.nthRule(req.closedNthRule());

        library.applyManualHours(closedWeekdays, req.closedOnHoliday(), nthRule, adminId);
        List<LibraryHours> current = hoursRepository.findByLibraryIdOrderByWeekdayAscPeriodAsc(id);
        if (!current.isEmpty()) {
            hoursRepository.deleteAllInBatch(current);
        }
        hoursRepository.saveAll(hours.stream()
                .map(h -> new LibraryHours(library, h.weekday(), h.period(), h.openTime(), h.closeTime()))
                .toList());
        libraryRepository.flush();
        return view(library);
    }

    /*
     * 좌표 검사 (수정·추가가 같이 씀)
     *  - 둘 중 하나만 오면 400 (반쪽 좌표 금지)
     *  - 서울 범위 밖이면 400 (DB CHECK와 같은 범위)
     *  - required = true면 둘 다 없어도 400 (지금은 안 씀. 좌표 없이 추가해도 됨: 지도에만 안 나옴)
     */
    static void checkCoordinates(BigDecimal lat, BigDecimal lng, boolean required) {
        if (lat == null && lng == null) {
            if (required) {
                throw invalid("lat");
            }
            return;
        }
        if (lat == null || lng == null) {
            throw invalid(lat == null ? "lat" : "lng");
        }
        if (lat.compareTo(LAT_MIN) < 0 || lat.compareTo(LAT_MAX) > 0) {
            throw invalid("lat");
        }
        if (lng.compareTo(LNG_MIN) < 0 || lng.compareTo(LNG_MAX) > 0) {
            throw invalid("lng");
        }
    }

    /* 상세 묶음 만들기: 도서관 + 운영 구간(요일 → 구간 순) + 연결 코드 */
    LibraryAdminView view(Library library) {
        return new LibraryAdminView(library,
                hoursRepository.findByLibraryIdOrderByWeekdayAscPeriodAsc(library.getId()),
                codeLinkRepository.findAllByLibraryIdOrderByIdAsc(library.getId()));
    }

    Library find(Long id) {
        return libraryRepository.findWithDistrictById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.LIBRARY_NOT_FOUND));
    }

    District findDistrict(String code) {
        return districtRepository.findById(code.strip()).orElseThrow(() -> invalid("districtCode"));
    }

    private static String strip(String s) {
        return s == null ? null : s.strip();
    }

    static BusinessException invalid(String field) {
        return new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", field));
    }

    /* [6단계] 대시보드 "파싱 실패" 수 */
    @Transactional(readOnly = true)
    public long countParseFail() {
        return libraryRepository.countByActiveTrueAndHoursParseOkFalseAndStatus(LibraryStatus.OPEN);
    }
}
