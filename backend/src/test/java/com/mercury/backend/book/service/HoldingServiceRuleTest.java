package com.mercury.backend.book.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.mercury.backend.book.dto.HoldingResponse.HoldingStatus;

/* [6.5] 소장 조회의 작은 규칙들 (외부 API·DB 없이) */
class HoldingServiceRuleTest {

    @Test
    void 연결표에_있는_코드만_우리_도서관_번호로() {
        Map<String, Long> d4l = Map.of("111453", 37L, "111065", 120L);
        assertThat(HoldingService.toLibraryIds(List.of("111453", "999999", "111065", "111453"), d4l))
                .containsExactly(37L, 120L);          // 모르는 코드 버림(C3), 같은 도서관 한 번
    }

    @Test
    void status는_더_나쁜_쪽() {
        assertThat(HoldingService.worse(HoldingStatus.OK, HoldingStatus.ERROR)).isEqualTo(HoldingStatus.ERROR);
        assertThat(HoldingService.worse(HoldingStatus.TIMEOUT, HoldingStatus.ERROR)).isEqualTo(HoldingStatus.TIMEOUT);
        assertThat(HoldingService.worse(HoldingStatus.TIMEOUT, HoldingStatus.SERVICE_LIMIT))
                .isEqualTo(HoldingStatus.SERVICE_LIMIT);
        assertThat(HoldingService.worse(HoldingStatus.OK, HoldingStatus.OK)).isEqualTo(HoldingStatus.OK);
    }
}
