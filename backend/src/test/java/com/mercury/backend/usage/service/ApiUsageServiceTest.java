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
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

import com.mercury.backend.global.config.TimeConfig;
import com.mercury.backend.usage.domain.ApiName;
import com.mercury.backend.usage.domain.ApiUsageDaily;
import com.mercury.backend.usage.repository.ApiUsageDailyRepository;

/*
 * [7.4] 외부 API 하루 몫 규칙 (NFR-10 ④⑦, ERD 4-21)
 * DB 없이: 저장소(인터페이스)만 가짜로 만들고 "오늘 줄이 이렇다"고 정해 줘요
 * 한도 = 개발 값 (소장 400, 상세 100, 수집 500, 여유 2500, 카카오 30000, 정보나루 합계 정지 450)
 */
class ApiUsageServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 3, 14, 30);
    private static final LocalDate TODAY = NOW.toLocalDate();

    private final ApiUsageDailyRepository repository = mock(ApiUsageDailyRepository.class);
    private final Clock clock = Clock.fixed(NOW.atZone(TimeConfig.SEOUL).toInstant(), TimeConfig.SEOUL);
    private final ApiUsageService service = new ApiUsageService(repository, clock, 400, 100, 500, 2500, 30000, 450);

    /* 오늘 줄 하나 만들기 (엔티티에 setter가 없어서 테스트에서만 필드에 직접 넣어요) */
    private static ApiUsageDaily row(ApiName name, int count, LocalDateTime stoppedAt) {
        ApiUsageDaily u = BeanUtils.instantiateClass(ApiUsageDaily.class);
        ReflectionTestUtils.setField(u, "apiName", name);
        ReflectionTestUtils.setField(u, "usageDate", TODAY);
        ReflectionTestUtils.setField(u, "callCount", count);
        ReflectionTestUtils.setField(u, "stoppedAt", stoppedAt);
        return u;
    }

    private void today(ApiUsageDaily u) {
        when(repository.findByApiNameAndUsageDate(u.getApiName(), TODAY)).thenReturn(Optional.of(u));
    }

    @Test
    void 몫이_남으면_1_더하고_true() {
        // 오늘 줄이 아직 없음 (가짜 저장소는 Optional.empty, 합계 0을 돌려줘요)
        assertThat(service.tryUse(ApiName.NARU_HOLDING)).isTrue();
        verify(repository).increase("NARU_HOLDING", TODAY, 400);
    }

    @Test
    void 줄_한도를_다_쓰면_false_멈춘_시각을_남긴다() {
        ApiUsageDaily holding = row(ApiName.NARU_HOLDING, 400, null);
        today(holding);

        assertThat(service.tryUse(ApiName.NARU_HOLDING)).isFalse();
        assertThat(holding.getStoppedAt()).isEqualTo(NOW);
        verify(repository, never()).increase(anyString(), any(), any());
    }

    @Test
    void 이미_멈춘_날은_숫자가_적어도_false() {
        // 카카오 -10으로 멈춘 경우: 우리 숫자는 12번뿐이어도 그날은 안 불러요
        today(row(ApiName.KAKAO_BOOK, 12, NOW.minusHours(1)));

        assertThat(service.tryUse(ApiName.KAKAO_BOOK)).isFalse();
        verify(repository, never()).increase(anyString(), any(), any());
    }

    @Test
    void 카카오_책_검색도_30000이면_멈춘다() {
        today(row(ApiName.KAKAO_BOOK, 30000, null));
        assertThat(service.tryUse(ApiName.KAKAO_BOOK)).isFalse();
    }

    @Test
    void 정보나루_합계가_정지_값이면_소장도_상세도_멈춘다() {
        ApiUsageDaily holding = row(ApiName.NARU_HOLDING, 300, null);
        ApiUsageDaily detail = row(ApiName.NARU_DETAIL, 90, null);
        ApiUsageDaily batch = row(ApiName.NARU_BATCH, 60, null);
        today(holding);
        when(repository.sumCallCount(eq(TODAY), any())).thenReturn(450L);     // 300 + 90 + 60
        when(repository.findByUsageDateOrderByApiNameAsc(TODAY)).thenReturn(List.of(batch, detail, holding));

        assertThat(service.tryUse(ApiName.NARU_HOLDING)).isFalse();      // 소장 줄 한도(400)는 안 넘었지만 합계로 멈춤
        assertThat(holding.getStoppedAt()).isEqualTo(NOW);
        assertThat(detail.getStoppedAt()).isEqualTo(NOW);
        assertThat(batch.getStoppedAt()).isNull();                       // 새벽 수집 줄은 표시 안 함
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
    void stopToday는_오늘_줄에_멈춘_시각을_한_번만_남긴다() {
        ApiUsageDaily kakao = row(ApiName.KAKAO_BOOK, 7, null);
        today(kakao);

        service.stopToday(ApiName.KAKAO_BOOK);
        assertThat(kakao.getStoppedAt()).isEqualTo(NOW);

        ReflectionTestUtils.setField(kakao, "stoppedAt", NOW.minusMinutes(5));
        service.stopToday(ApiName.KAKAO_BOOK);                           // 두 번째는 처음 시각 그대로
        assertThat(kakao.getStoppedAt()).isEqualTo(NOW.minusMinutes(5));
    }

    @Test
    void stopToday인데_오늘_줄이_없으면_아무것도_안_한다() {
        service.stopToday(ApiName.KAKAO_BOOK);                           // 예외 없이 끝나면 통과
        verify(repository, never()).increase(anyString(), any(), any());
    }
}
