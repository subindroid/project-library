package com.mercury.backend.usage.repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mercury.backend.usage.domain.ApiName;
import com.mercury.backend.usage.domain.ApiUsageDaily;

public interface ApiUsageDailyRepository extends JpaRepository<ApiUsageDaily, Long> {

    Optional<ApiUsageDaily> findByApiNameAndUsageDate(ApiName apiName, LocalDate usageDate);

    /*
     * 오늘 줄이 없으면 1로 만들고, 있으면 +1 (한 문장이라 동시에 눌러도 숫자가 안 빠짐)
     * nativeQuery = JPQL이 아니라 MySQL 문장 그대로. UQ(api_name, usage_date)에 걸리면 UPDATE 쪽으로 가요
     */
    @Modifying
    @Query(value = """
            INSERT INTO api_usage_daily (api_name, usage_date, call_count, daily_limit)
            VALUES (:apiName, :usageDate, 1, :dailyLimit)
            ON DUPLICATE KEY UPDATE call_count = call_count + 1
            """, nativeQuery = true)
    int increase(@Param("apiName") String apiName, @Param("usageDate") LocalDate usageDate,
            @Param("dailyLimit") Integer dailyLimit);

    // [8.2] 그날 줄 전부 (관리자 대시보드 API-ADM-01)
    List<ApiUsageDaily> findByUsageDateOrderByApiNameAsc(LocalDate usageDate);

    /*
     * [7.4] 그날 여러 줄의 호출 수 합 (정보나루 4줄 합 → 전체 95% 정지, NFR-10 ④)
     * JPQL = 표 이름 대신 엔티티 이름(ApiUsageDaily)·필드 이름(callCount)으로 써요
     * coalesce(…, 0) = 줄이 하나도 없으면 sum이 null이라 0으로 바꿈
     */
    @Query("select coalesce(sum(u.callCount), 0) from ApiUsageDaily u where u.usageDate = :usageDate and u.apiName in :names")
    long sumCallCount(@Param("usageDate") LocalDate usageDate, @Param("names") Collection<ApiName> names);

    /*
     * [7.4 보정] 오늘 줄의 호출 수·멈춘 시각을 DB에서 바로 (엔티티가 아니라 값으로)
     * select new … = 결과를 TodayUsage 생성자로 바로 만들어요. 값이라 1차 캐시를 안 거쳐서 늘 지금 DB 숫자예요
     */
    @Query("select new com.mercury.backend.usage.repository.TodayUsage(u.callCount, u.stoppedAt) "
            + "from ApiUsageDaily u where u.apiName = :apiName and u.usageDate = :usageDate")
    Optional<TodayUsage> findToday(@Param("apiName") ApiName apiName, @Param("usageDate") LocalDate usageDate);

    /*
     * [7.4 보정] 그날 여러 줄에 "멈춘 시각"을 UPDATE 한 문장으로 (아직 비어 있는 줄만 → 처음 멈춘 시각이 남음)
     * 엔티티를 고쳐서 저장(변경 감지)하면 엔티티에 남은 옛 call_count까지 같이 덮어써서 숫자가 줄어들 수 있었어요
     * clearAutomatically는 안 씀: 켜면 부른 쪽이 들고 있던 다른 엔티티까지 1차 캐시에서 떨어져 나가요
     */
    @Modifying
    @Query("update ApiUsageDaily u set u.stoppedAt = :now "
            + "where u.usageDate = :usageDate and u.apiName in :names and u.stoppedAt is null")
    int markStopped(@Param("names") Collection<ApiName> names, @Param("usageDate") LocalDate usageDate,
            @Param("now") LocalDateTime now);
}
