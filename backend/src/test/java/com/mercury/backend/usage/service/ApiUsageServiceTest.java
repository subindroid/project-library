package com.mercury.backend.usage.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.mercury.backend.global.config.TimeConfig;
import com.mercury.backend.usage.domain.ApiName;
import com.mercury.backend.usage.repository.ApiUsageDailyRepository;
import com.mercury.backend.usage.repository.TodayUsage;

/*
 * [7.4] 외부 API 하루 몫 규칙 (NFR-10 ④⑦, ERD 4-21)
 * DB 없이: 저장소(인터페이스)만 가짜로 만들고 "오늘 줄이 이렇다"고 정해 줘요
 * 한도 = 개발 값 (소장 400, 상세 100, 수집 500, 여유 2500, 카카오 30000, 정보나루 합계 정지 450)
 * [7.4 보정] 오늘 숫자는 findToday(값), 멈춤 표시는 markStopped(UPDATE 한 문장)로 → 그 두 메서드를 보고 확인해요
 */
class ApiUsageServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 3, 14, 30);
    private static final LocalDate TODAY = NOW.toLocalDate();

    private final ApiUsageDailyRepository repository = mock(ApiUsageDailyRepository.class);
    private final Clock clock = Clock.fixed(NOW.atZone(TimeConfig.SEOUL).toInstant(), TimeConfig.SEOUL);
    private final ApiUsageService service = new ApiUsageService(repository, clock, 400, 100, 500, 2500, 30000, 450);

    /* "오늘 이 API 줄은 count번 불렀고, 멈춘 시각은 stoppedAt" 이라고 가짜 저장소에 정해 두기 */
    private void today(ApiName name, int count, LocalDateTime stoppedAt) {
        when(repository.findToday(name, TODAY)).thenReturn(Optional.of(new TodayUsage(count, stoppedAt)));
    }

    @Test
    void 몫이_남으면_1_더하고_true() {
        // 오늘 줄이 아직 없음 (가짜 저장소는 Optional.empty, 합계 0을 돌려줘요)
        assertThat(service.tryUse(ApiName.NARU_HOLDING)).isTrue();
        verify(repository).increase("NARU_HOLDING", TODAY, 400);
    }

    @Test
    void 줄_한도를_다_쓰면_false_멈춘_시각을_남긴다() {
        today(ApiName.NARU_HOLDING, 400, null);

        assertThat(service.tryUse(ApiName.NARU_HOLDING)).isFalse();
        verify(repository).markStopped(List.of(ApiName.NARU_HOLDING), TODAY, NOW);
        verify(repository, never()).increase(anyString(), any(), any());
    }

    @Test
    void 이미_멈춘_날은_숫자가_적어도_false() {
        // 카카오 -10으로 멈춘 경우: 우리 숫자는 12번뿐이어도 그날은 안 불러요
        today(ApiName.KAKAO_BOOK, 12, NOW.minusHours(1));

        assertThat(service.tryUse(ApiName.KAKAO_BOOK)).isFalse();
        verify(repository, never()).increase(anyString(), any(), any());
        verify(repository, never()).markStopped(any(), any(), any());    // 이미 남아 있으니 다시 안 남김
    }

    @Test
    void 카카오_책_검색도_30000이면_멈춘다() {
        today(ApiName.KAKAO_BOOK, 30000, null);
        assertThat(service.tryUse(ApiName.KAKAO_BOOK)).isFalse();
        verify(repository).markStopped(List.of(ApiName.KAKAO_BOOK), TODAY, NOW);
    }

    @Test
    void 정보나루_합계가_정지_값이면_소장도_상세도_멈춘다() {
        today(ApiName.NARU_HOLDING, 300, null);
        when(repository.sumCallCount(eq(TODAY), any())).thenReturn(450L);     // 300 + 90 + 60

        assertThat(service.tryUse(ApiName.NARU_HOLDING)).isFalse();      // 소장 줄 한도(400)는 안 넘었지만 합계로 멈춤
        verify(repository).markStopped(ApiUsageService.NARU_STOPPABLE, TODAY, NOW);   // 새벽 수집 줄은 빠진 3개
        assertThat(ApiUsageService.NARU_STOPPABLE).doesNotContain(ApiName.NARU_BATCH);
        verify(repository, never()).increase(anyString(), any(), any());
    }

    @Test
    void 정보나루_합계가_정지_값_바로_아래면_부른다() {
        when(repository.sumCallCount(eq(TODAY), any())).thenReturn(449L);
        assertThat(service.tryUse(ApiName.NARU_DETAIL)).isTrue();
        verify(repository).increase("NARU_DETAIL", TODAY, 100);
    }

    @Test
    void 새벽_수집은_합계가_넘어도_자기_몫_안에서_계속() {
        when(repository.sumCallCount(eq(TODAY), any())).thenReturn(28_600L);

        assertThat(service.tryUse(ApiName.NARU_BATCH)).isTrue();
        verify(repository).increase("NARU_BATCH", TODAY, 500);
        verify(repository, never()).sumCallCount(any(), any());          // 수집은 합계를 아예 안 봐요
    }

    @Test
    void 한도가_없는_API는_세기만() {
        assertThat(service.tryUse(ApiName.NLK)).isTrue();
        verify(repository).increase("NLK", TODAY, null);
    }

    @Test
    void stopToday는_그_API_줄에_UPDATE_한_번() {
        service.stopToday(ApiName.KAKAO_BOOK);
        // "아직 멈춘 시각이 비어 있는 줄만" 고치는 건 UPDATE 문장 안의 조건(stoppedAt is null)이에요 (DB 확인은 6장)
        verify(repository).markStopped(List.of(ApiName.KAKAO_BOOK), TODAY, NOW);
        verify(repository, never()).increase(anyString(), any(), any());
    }
}
