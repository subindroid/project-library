package com.mercury.backend.library.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.library.domain.District;
import com.mercury.backend.library.domain.ExternalSource;
import com.mercury.backend.library.domain.Library;
import com.mercury.backend.library.domain.LibraryCodeLink;
import com.mercury.backend.library.domain.LibraryType;
import com.mercury.backend.library.domain.LinkStatus;
import com.mercury.backend.library.domain.ReviewReason;
import com.mercury.backend.library.dto.CodeLinkActionRequest;
import com.mercury.backend.library.repository.DistrictRepository;
import com.mercury.backend.library.repository.LibraryCodeLinkRepository;
import com.mercury.backend.library.repository.LibraryRepository;

import lombok.RequiredArgsConstructor;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/*
 * [8.2] 관리자 코드 연결·승인 A2 (API-ADM-10·11, 요구사항 ADM-03·DATA-07)
 * 수집(5.2b)은 새 일련번호를 후보로 올리고, 바뀐 값은 CHANGED로 표시만 해요. 여기서 사람이 정해요
 */
@Service
@RequiredArgsConstructor
public class CodeLinkAdminService {

    static final int MAX_SIZE = 100;

    private final LibraryCodeLinkRepository codeLinkRepository;
    private final LibraryRepository libraryRepository;
    private final DistrictRepository districtRepository;
    private final JsonMapper jsonMapper;
    private final Clock clock;

    /* API-ADM-10 확인 필요 목록. source = SEOUL/D4L/NLK, reason = NEW_CODE/CHANGED/MISSING (없어도 됨) */
    @Transactional(readOnly = true)
    public Page<LibraryCodeLink> needReview(ExternalSource source, ReviewReason reason, int page, int size) {
        if (page < 0) {
            throw invalid("page");
        }
        if (size < 1 || size > MAX_SIZE) {
            throw invalid("size");
        }
        return codeLinkRepository.findNeedReview(source, reason, PageRequest.of(page, size));
    }

    /* API-ADM-11 처리. 처리한 뒤의 줄을 돌려줌 */
    @Transactional
    public LibraryCodeLink handle(Long id, CodeLinkActionRequest req, Long adminId) {
        LibraryCodeLink link = codeLinkRepository.findWithLibraryById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        LocalDateTime now = LocalDateTime.now(clock);
        switch (req.action()) {
            case CONFIRM -> confirm(link, adminId, now);
            case CHANGE -> change(link, req.libraryId(), adminId, now);
            case REJECT -> link.reject(adminId);
            case ACKNOWLEDGE -> acknowledge(link, adminId);
            case APPLY -> apply(link, adminId);
        }
        codeLinkRepository.flush();   // 지금 UPDATE → UQ 같은 DB 오류도 여기서 나게
        return link;
    }

    /*
     * CONFIRM: 후보만 가능
     *  - 후보에 도서관이 붙어 있으면 그 도서관으로 확정
     *  - 서울 새 코드(도서관 없음)면 ext 값으로 도서관을 새로 만들고 확정
     *  - 정보나루·국립 코드인데 도서관이 없으면 400 → CHANGE로 도서관을 골라야 함
     */
    private void confirm(LibraryCodeLink link, Long adminId, LocalDateTime now) {
        if (link.getStatus() != LinkStatus.SUGGESTED) {
            throw invalid("action");
        }
        Library library = link.getLibrary();
        if (library == null) {
            if (link.getSource() != ExternalSource.SEOUL) {
                throw invalid("libraryId");
            }
            library = libraryRepository.save(newLibraryFrom(link, adminId));
        } else {
            checkFree(library.getId(), link);
        }
        link.confirm(library, false, adminId, now);
    }

    /* CHANGE: 관리자가 고른 도서관에 붙이기 (상태 상관없이, 거절했던 줄도) */
    private void change(LibraryCodeLink link, Long libraryId, Long adminId, LocalDateTime now) {
        if (libraryId == null) {
            throw invalid("libraryId");
        }
        Library library = libraryRepository.findById(libraryId)
                .orElseThrow(() -> new BusinessException(ErrorCode.LIBRARY_NOT_FOUND));
        checkFree(library.getId(), link);
        link.confirm(library, true, adminId, now);
    }

    /* ACKNOWLEDGE: 연결된 줄의 CHANGED·MISSING 사유만 지움 */
    private void acknowledge(LibraryCodeLink link, Long adminId) {
        if (link.getStatus() != LinkStatus.CONFIRMED || link.getReviewReason() == null) {
            throw invalid("action");
        }
        link.clearReview(adminId);
    }

    /*
     * APPLY: CHANGED 승인 → 서울 값을 도서관에 덮어쓰기 ("이름·주소 변경 승인하면 도서관에 덮어씀", API v2 ADM-11)
     * 이름·주소·좌표(서울 안일 때만)·구(있는 구일 때만)·전화·홈페이지. 운영시간은 원래 수집이 덮어쓰는 칸이라 여기서 안 함
     */
    private void apply(LibraryCodeLink link, Long adminId) {
        Library library = link.getLibrary();
        if (link.getStatus() != LinkStatus.CONFIRMED || link.getReviewReason() != ReviewReason.CHANGED
                || library == null) {
            throw invalid("action");
        }
        Map<String, Object> detail = readDetail(link.getExtDetail());
        BigDecimal lat = link.getExtLat();
        BigDecimal lng = link.getExtLng();
        if (lat == null || lng == null || !GeocodeService.inSeoul(lat, lng)) {
            lat = null;                                              // 서울 밖·반쪽 좌표는 안 옮김
            lng = null;
        }
        District district = districtRepository.findById(text(detail, "districtCode", "")).orElse(null);
        library.editByAdmin(link.getExtName(), null, district, link.getExtAddress(),
                detail.containsKey("phone") ? text(detail, "phone", "") : null,          // 키가 있고 값이 null이면 지움("")
                detail.containsKey("homepage") ? text(detail, "homepage", "") : null,
                lat, lng, null, null, null, null, adminId);
        link.clearReview(adminId);
    }

    /* 서울 새 코드 → 새 도서관 (ext_name·ext_address·좌표 + ext_detail의 구·종류·전화·홈페이지·원문) */
    private Library newLibraryFrom(LibraryCodeLink link, Long adminId) {
        Map<String, Object> d = readDetail(link.getExtDetail());
        if (link.getExtName() == null || link.getExtAddress() == null) {
            throw invalid("action");
        }
        District district = districtRepository.findById(text(d, "districtCode", ""))
                .orElseThrow(() -> invalid("districtCode"));          // 구를 모르면 ADM-07로 만들고 CHANGE
        LibraryType type;
        try {
            type = LibraryType.valueOf(text(d, "libraryType", "SMALL"));
        } catch (IllegalArgumentException e) {
            throw invalid("libraryType");
        }
        BigDecimal lat = link.getExtLat();
        BigDecimal lng = link.getExtLng();
        if (lat == null || lng == null || !GeocodeService.inSeoul(lat, lng)) {
            lat = null;
            lng = null;
        }
        return Library.createFromSeoul(link.getExtName(), type, district, link.getExtAddress(),
                emptyToNull(text(d, "phone", null)), emptyToNull(text(d, "homepage", null)), lat, lng,
                text(d, "hours", null), text(d, "closed", null), adminId);
    }

    /* 같은 도서관에 같은 출처의 다른 줄이 이미 있으면 409 (UQ(library_id, source)) */
    private void checkFree(Long libraryId, LibraryCodeLink link) {
        if (codeLinkRepository.existsByLibraryIdAndSourceAndIdNot(libraryId, link.getSource(), link.getId())) {
            throw new BusinessException(ErrorCode.CODE_LINK_TAKEN);
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> readDetail(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return jsonMapper.readValue(json, Map.class);
        } catch (JacksonException e) {
            return Map.of();                                          // 옛 형식 등 못 읽으면 빈 것으로
        }
    }

    /* Map 값 → 글자. 없거나 null이면 fallback */
    private static String text(Map<String, Object> m, String key, String fallback) {
        Object v = m.get(key);
        return v == null ? fallback : v.toString();
    }

    private static String emptyToNull(String s) {
        return (s == null || s.isBlank()) ? null : s;
    }

    private static BusinessException invalid(String field) {
        return new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", field));
    }

    /* [6단계] 대시보드 "코드 연결 확인 필요" 수 */
    @Transactional(readOnly = true)
    public long countNeedReview() {
        return codeLinkRepository.countNeedReview();
    }
}
