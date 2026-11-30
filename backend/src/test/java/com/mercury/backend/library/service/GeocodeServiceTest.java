package com.mercury.backend.library.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.mercury.backend.global.exception.BusinessException;

/* [8.2] ADM-18 좌표 찾기: 숫자 바꾸기·서울 범위·빈 주소 */
class GeocodeServiceTest {

    @Test
    void 글자_좌표를_소수_7자리_숫자로() {
        assertThat(GeocodeService.number("37.563532")).isEqualByComparingTo("37.5635320");
        assertThat(GeocodeService.number("37.563532").scale()).isEqualTo(7);
        assertThat(GeocodeService.number("abc")).isNull();
        assertThat(GeocodeService.number(null)).isNull();
    }

    @Test
    void 서울_범위() {
        assertThat(GeocodeService.inSeoul(new BigDecimal("37.5635"), new BigDecimal("126.9084"))).isTrue();
        assertThat(GeocodeService.inSeoul(new BigDecimal("35.1796"), new BigDecimal("129.0756"))).isFalse();   // 부산
    }

    @Test
    void 빈_주소는_카카오를_안_부르고_400() {
        GeocodeService service = new GeocodeService(null);   // 클라이언트까지 가면 NullPointerException → 400이 먼저인지 확인

        assertThatThrownBy(() -> service.search("  ")).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.search("가".repeat(201))).isInstanceOf(BusinessException.class);
    }
}
