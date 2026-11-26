package com.mercury.backend.book.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import org.springframework.test.util.ReflectionTestUtils;

import com.mercury.backend.book.dto.HoldingResponse.HoldingStatus;
import com.mercury.backend.library.domain.Library;
import com.mercury.backend.library.domain.LibraryStatus;

/* [6.5] 소장 조회의 작은 규칙들 (외부 API·DB 없이). [7.1] 고른 시간에 열림 배지 더함 */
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

    @Test
    void 고른_시간에_열림_배지는_휴관중_false_모름_null() {
        Library open = library(LibraryStatus.OPEN);
        assertThat(HoldingService.openAtChosenTime(open, List.of("WEEKDAY_EVENING"))).isTrue();
        assertThat(HoldingService.openAtChosenTime(open, List.of())).isFalse();         // 열지만 그 시간엔 아님
        assertThat(HoldingService.openAtChosenTime(open, null)).isNull();               // 운영시간 모름 (맵에 없음)
        assertThat(HoldingService.openAtChosenTime(library(LibraryStatus.CLOSED_TEMP), null)).isFalse();
    }

    private static Library library(LibraryStatus status) {
        try {
            var c = Library.class.getDeclaredConstructor();
            c.setAccessible(true);
            Library l = c.newInstance();
            ReflectionTestUtils.setField(l, "status", status);
            return l;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
