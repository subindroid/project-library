package com.mercury.backend.usage.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.usage.domain.ApiName;
import com.mercury.backend.usage.domain.ApiUsageDaily;
import com.mercury.backend.usage.repository.ApiUsageDailyRepository;

/*
 * [6.5] 외부 API 하루 몫 세기 (NFR-10, 규칙 C5·B8)
 * external/ 클라이언트가 부르기 직전에 tryUse(…)를 부르고, 몫이 남았으면 +1 → true, 다 썼으면 false
 * → 클라이언트가 false면 예외를 던짐 (정보나루 = ApiLimitReachedException)
 *
 * [7.4] 바뀐 것 (NFR-10 ④⑥⑦, ERD 4-21)
 * 1) 한도 값을 모두 application.properties(← .env)에서 받음. 기본값 = 개발(IP 등록 전), 서버 .env = 운영 값
 * 2) 오늘 줄에 stopped_at이 있으면 숫자와 상관없이 그날은 멈춤 (카카오 -10 때문에 따로 멈춘 경우)
 * 3) 정보나루 4줄 합이 전체 정지 값(운영 28,500 = 95%) 이상이면 NARU_BATCH(새벽 수집)만 빼고 멈춤
 * 4) stopToday(…): 외부 API가 "오늘 한도 초과"라고 답하면 부르는 쪽이 이걸로 그날 멈춤을 남김. (카카오 -10)
 */
@Service
public class ApiUsageService {

    /* 전체 합계가 넘으면 멈추는 정보나루 줄 (새벽 수집 NARU_BATCH는 빠짐, ERD 4-21 "새벽 수집만 허용") */
    static final Set<ApiName> NARU_STOPPABLE = EnumSet.of(ApiName.NARU_HOLDING, ApiName.NARU_DETAIL, ApiName.NARU_SPARE);
    /* 합계에 들어가는 정보나루 줄 4개 */
    static final List<ApiName> NARU_ALL = List.of(ApiName.NARU_HOLDING, ApiName.NARU_DETAIL, ApiName.NARU_BATCH,
            ApiName.NARU_SPARE);

    private final ApiUsageDailyRepository repository;
    private final Clock clock;
    private final Map<ApiName, Integer> limits = new EnumMap<>(ApiName.class);   // 여기 없는 API = 세기만
    private final int naruTotalStopAt;

    /*
     * 한도 값은 application.properties의 usage.* 줄에서 들어와요 (그 줄은 .env의 USAGE_* 값을 읽음)
     * : 뒤 숫자 = 설정이 아예 없을 때 쓰는 값 (테스트·설정 빠뜨림 대비). 개발 기준 (NFR-10 ③④)
     */
    public ApiUsageService(ApiUsageDailyRepository repository, Clock clock,
            @Value("${usage.limit.naru-holding:400}") int naruHolding,
            @Value("${usage.limit.naru-detail:100}") int naruDetail,
            @Value("${usage.limit.naru-batch:500}") int naruBatch,
            @Value("${usage.limit.naru-spare:2500}") int naruSpare,
            @Value("${usage.limit.kakao-book:30000}") int kakaoBook,
            @Value("${usage.naru-total.stop-at:450}") int naruTotalStopAt) {
        this.repository = repository;
        this.clock = clock;
        limits.put(ApiName.NARU_HOLDING, naruHolding);
        limits.put(ApiName.NARU_DETAIL, naruDetail);
        limits.put(ApiName.NARU_BATCH, naruBatch);
        limits.put(ApiName.NARU_SPARE, naruSpare);
        limits.put(ApiName.KAKAO_BOOK, kakaoBook);
        this.naruTotalStopAt = naruTotalStopAt;
    }

    /*
     * 한 번 부를게요 → 몫이 남았으면 +1 하고 true, 멈춰야 하면 +1 없이 false
     * (예외를 던지면 이 트랜잭션이 되돌려져서 stopped_at이 안 남아요 → 그래서 true/false로 돌려주고, 던지는 건 부른 쪽이)
     * REQUIRES_NEW = 부른 쪽 트랜잭션과 따로 바로 저장 (부른 쪽이 나중에 실패해도 센 숫자는 남아요. 실제로 불렀으니까)
     * [7.4] 검사 순서: ① 이미 멈춘 날인가 ② 이 줄 한도를 다 썼나 ③ 정보나루 전체 합계가 정지 값 이상인가
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean tryUse(ApiName apiName) {
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDate today = now.toLocalDate();
        Integer limit = limits.get(apiName);          // 없으면 null = 세기만
        ApiUsageDaily row = repository.findByApiNameAndUsageDate(apiName, today).orElse(null);

        // ① 오늘 이미 멈춤 (한도에 닿았거나, 카카오가 -10을 줘서 stopToday로 멈춘 날). 다음 날은 새 줄이라 자동으로 풀려요
        if (row != null && row.getStoppedAt() != null) {
            return false;
        }
        // ② 이 줄 한도를 다 씀 → 멈춘 시각을 남기고 false
        if (row != null && limit != null && row.getCallCount() >= limit) {
            row.markStopped(now);                     // 트랜잭션 끝에 UPDATE (변경 감지)
            return false;
        }
        // ③ 정보나루 전체 합계 (새벽 수집은 검사 안 함 → 수집은 자기 몫 500 안에서 계속)
        if (NARU_STOPPABLE.contains(apiName) && repository.sumCallCount(today, NARU_ALL) >= naruTotalStopAt) {
            stopNaruRows(today, now);
            return false;
        }
        repository.increase(apiName.name(), today, limit);
        return true;
    }

    /*
     * [7.4] 외부 API가 "오늘 허용 횟수를 넘었다"고 답했을 때 (카카오 -10, NFR-10 ⑦)
     * 우리가 센 숫자는 아직 한도 전이어도 그날은 멈춤 → 다음 tryUse부터 false (①)
     * 부를 때 tryUse로 이미 +1 해서 오늘 줄은 있음. -> 없으면 아무것도 안 함
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void stopToday(ApiName apiName) {
        LocalDateTime now = LocalDateTime.now(clock);
        repository.findByApiNameAndUsageDate(apiName, now.toLocalDate())
                .ifPresent(row -> row.markStopped(now));
    }

    /* 전체 정지: 오늘 줄이 있는 정보나루 용도(새벽 수집 빼고)에 멈춘 시각을 남김 → 관리자 화면 "오늘 중단됨" */
    private void stopNaruRows(LocalDate today, LocalDateTime now) {
        for (ApiUsageDaily row : repository.findByUsageDateOrderByApiNameAsc(today)) {
            if (NARU_STOPPABLE.contains(row.getApiName())) {
                row.markStopped(now);
            }
        }
    }

    /* [8.2] 오늘 외부 API 줄 전부 (관리자 대시보드 API-ADM-01). 아직 한 번도 안 부른 API는 줄이 없다 */
    @Transactional(readOnly = true)
    public List<ApiUsageDaily> today() {
        return repository.findByUsageDateOrderByApiNameAsc(LocalDate.now(clock));
    }
}
