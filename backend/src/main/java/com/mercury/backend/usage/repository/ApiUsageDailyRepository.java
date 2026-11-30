package com.mercury.backend.usage.repository;

import java.time.LocalDate;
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
}
