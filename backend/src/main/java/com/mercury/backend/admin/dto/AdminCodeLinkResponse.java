package com.mercury.backend.admin.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;

import com.mercury.backend.global.config.TimeConfig;
import com.mercury.backend.library.domain.ExternalSource;
import com.mercury.backend.library.domain.Library;
import com.mercury.backend.library.domain.LibraryCodeLink;
import com.mercury.backend.library.domain.LinkStatus;
import com.mercury.backend.library.domain.MatchMethod;
import com.mercury.backend.library.domain.ReviewReason;

/*
 * [8.2] 코드 연결 한 줄 (API-ADM-10 목록, ADM-11 처리 결과)
 * ext* = 외부 데이터의 마지막 값, library = 지금 우리 도서관 값 → 화면이 나란히 놓고 비교 (ADM-03)
 * extDetail = 나머지 값 JSON 글자 그대로 ({"phone":…, "homepage":…, "hours":…, "districtCode":…}) → 화면에서 JSON.parse
 */
public record AdminCodeLinkResponse(
        Long id,
        ExternalSource source,
        String sourceCode,
        LinkStatus status,
        ReviewReason reviewReason,
        MatchMethod matchMethod,
        String extName,
        String extAddress,
        BigDecimal extLat,
        BigDecimal extLng,
        String extDetail,
        LinkedLibrary library,        // 붙은 도서관이 없으면 null (서울 새 코드 등)
        OffsetDateTime lastSeenAt,
        OffsetDateTime confirmedAt) {

    public record LinkedLibrary(Long id, String name, String address, String phone, String homepageUrl,
            BigDecimal lat, BigDecimal lng, boolean active) {

        static LinkedLibrary from(Library l) {
            return l == null ? null : new LinkedLibrary(l.getId(), l.getName(), l.getAddress(), l.getPhone(),
                    l.getHomepageUrl(), l.getLat(), l.getLng(), l.isActive());
        }
    }

    public static AdminCodeLinkResponse from(LibraryCodeLink c) {
        return new AdminCodeLinkResponse(c.getId(), c.getSource(), c.getSourceCode(), c.getStatus(),
                c.getReviewReason(), c.getMatchMethod(), c.getExtName(), c.getExtAddress(), c.getExtLat(),
                c.getExtLng(), c.getExtDetail(), LinkedLibrary.from(c.getLibrary()), seoul(c.getLastSeenAt()),
                seoul(c.getConfirmedAt()));
    }

    private static OffsetDateTime seoul(LocalDateTime t) {
        return t == null ? null : t.atZone(TimeConfig.SEOUL).toOffsetDateTime();
    }
}
