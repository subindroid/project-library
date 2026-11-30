package com.mercury.backend.usage.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.usage.domain.ApiName;
import com.mercury.backend.usage.domain.ApiUsageDaily;
import com.mercury.backend.usage.repository.ApiUsageDailyRepository;

/*
 * [6.5] 외부 API 하루 몫 세기 (NFR-10, 규칙 C5·B8)
 * external/ 클라이언트가 부르기 직전에 tryUse(…)를 불러요. 몫이 남았으면 +1 → true, 다 썼으면 false
 * → 클라이언트가 false면 ApiLimitReachedException을 던져요
 * 한도(개발 값, API 목록 4장): NARU_HOLDING 400 · NARU_DETAIL 100. 서버 IP 등록 뒤 운영 값은 .env로 올려요
 * 80% 경고·전체 합계(28,500) 같은 나머지는 7.4(관리자 화면)에서
 */
@Service
public class ApiUsageService {

    private final ApiUsageDailyRepository repository;
    private final Clock clock;
    private final Map<ApiName, Integer> limits = new EnumMap<>(ApiName.class);

    public ApiUsageService(ApiUsageDailyRepository repository, Clock clock,
            @Value("${usage.limit.naru-holding:400}") int naruHolding,
            @Value("${usage.limit.naru-detail:100}") int naruDetail) {
        this.repository = repository;
        this.clock = clock;
        limits.put(ApiName.NARU_HOLDING, naruHolding);
        limits.put(ApiName.NARU_DETAIL, naruDetail);
    }

    /*
     * 한 번 부를게요 → 몫이 남았으면 +1 하고 true, 다 썼으면 +1 없이 false
     * (예외를 던지면 이 트랜잭션이 되돌려져서 stopped_at이 안 남아요 → 그래서 true/false로 돌려주고, 던지는 건 부른 쪽이)
     * REQUIRES_NEW = 부른 쪽 트랜잭션과 따로 바로 저장 (부른 쪽이 나중에 실패해도 센 숫자는 남아요. 실제로 불렀으니까)
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean tryUse(ApiName apiName) {
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDate today = now.toLocalDate();
        Integer limit = limits.get(apiName);          // 없으면 null = 세기만
        if (limit != null) {
            ApiUsageDaily row = repository.findByApiNameAndUsageDate(apiName, today).orElse(null);
            if (row != null && row.getCallCount() >= limit) {
                row.markStopped(now);                 // 트랜잭션 끝에 UPDATE (변경 감지)
                return false;
            }
        }
        repository.increase(apiName.name(), today, limit);
        return true;
    }

    /* [8.2] 오늘 외부 API 줄 전부 (관리자 대시보드 API-ADM-01). 아직 한 번도 안 부른 API는 줄이 없어요 */
    @Transactional(readOnly = true)
    public List<ApiUsageDaily> today() {
        return repository.findByUsageDateOrderByApiNameAsc(LocalDate.now(clock));
    }
}
