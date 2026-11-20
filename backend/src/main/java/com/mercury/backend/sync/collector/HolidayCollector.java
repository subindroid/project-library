package com.mercury.backend.sync.collector;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import com.mercury.backend.external.holiday.HolidayClient;
import com.mercury.backend.external.holiday.HolidayItem;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.library.service.HolidaySyncService;
import com.mercury.backend.sync.domain.IssueType;
import com.mercury.backend.sync.domain.SyncCounts;
import com.mercury.backend.sync.domain.SyncType;
import com.mercury.backend.sync.domain.TriggerType;
import com.mercury.backend.sync.dto.IssueData;
import com.mercury.backend.sync.service.SyncLogService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/*
 * [6.4] 공휴일 수집 HOLIDAY (규칙 6-5 H1~H6, 매월 1일 03:10)
 * 올해·내년 2번 부름 → isHoliday = Y만 → 그 해가 1건 이상이면 그 해를 통째로 바꿈
 * 올해가 0건이면 실패(이상한 일), 내년 0건은 "아직 없음"으로 두고 그 해는 안 건드림
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class HolidayCollector {

    private static final DateTimeFormatter YYYYMMDD = DateTimeFormatter.BASIC_ISO_DATE;   // 20260101

    private final HolidayClient holidayClient;
    private final Retrier retrier;
    private final HolidaySyncService holidaySyncService;
    private final SyncLogService syncLogService;
    private final Clock clock;

    @Async
    public void collectAsync(TriggerType trigger, Long triggeredBy) {
        collect(trigger, triggeredBy);
    }

    public Long collect(TriggerType trigger, Long triggeredBy) {
        Long logId;
        try {
            logId = syncLogService.start(SyncType.HOLIDAY, trigger, triggeredBy);
        } catch (BusinessException e) {
            log.warn("HOLIDAY 수집 건너뜀: 이미 도는 중");
            return null;
        }
        int[] retries = {0};
        int received = 0;
        try {
            int thisYear = LocalDate.now(clock).getYear();
            Map<Integer, Map<LocalDate, String>> toSave = new LinkedHashMap<>();
            List<IssueData> issues = new ArrayList<>();
            List<String> notes = new ArrayList<>();
            int excluded = 0;
            int fixed = 0;

            for (int year : List.of(thisYear, thisYear + 1)) {
                List<HolidayItem> items = retrier.call("특일 정보 " + year + "년", retries, () -> holidayClient.fetchYear(year));
                received += items.size();
                Map<LocalDate, String> days = new LinkedHashMap<>();
                for (HolidayItem item : items) {
                    if (!"Y".equals(item.isHoliday())) {
                        continue;                                           // H2: 쉬는 날만
                    }
                    LocalDate date = toDate(item.locdate());
                    if (date == null || date.getYear() != year) {          // H3
                        excluded++;
                        issues.add(new IssueData(IssueType.EXCLUDED, "H3", String.valueOf(year), item.locdate(), "날짜(8자리)가 아님"));
                        continue;
                    }
                    if (item.dateName() == null || item.dateName().isBlank()) {   // H4
                        fixed++;
                        issues.add(new IssueData(IssueType.FIXED, "H4", date.toString(), item.dateName(), "이름이 비어 '공휴일'로 저장"));
                    }
                    days.putIfAbsent(date, item.dateName());                // H5: 같은 날 두 번이면 하나만
                }
                if (days.isEmpty()) {
                    if (year == thisYear) {
                        throw new IllegalStateException(year + "년 공휴일이 0건");   // H6: 올해 0건은 이상한 일
                    }
                    notes.add(year + "년 0건(아직 없음)");                    // 내년: 그 해는 그대로 둠
                    continue;
                }
                toSave.put(year, days);
                notes.add(year + "년 " + days.size() + "건");
            }

            int saved = holidaySyncService.replaceYears(toSave, LocalDateTime.now(clock));
            String detail = String.join(" / ", notes);
            syncLogService.succeed(logId, new SyncCounts(retries[0], received, saved, fixed, excluded, 0, 0, detail), issues);
            log.info("HOLIDAY 수집 성공: {}", detail);
        } catch (RuntimeException e) {
            String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            log.warn("HOLIDAY 수집 실패: {}", message);
            syncLogService.fail(logId, retries[0], received, message);
        }
        return logId;
    }

    /* "20260101" → 2026-01-01. 아니면 null */
    static LocalDate toDate(String locdate) {
        if (locdate == null || !locdate.strip().matches("\\d{8}")) {
            return null;
        }
        try {
            return LocalDate.parse(locdate.strip(), YYYYMMDD);
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}