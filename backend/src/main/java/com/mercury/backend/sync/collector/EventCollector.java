package com.mercury.backend.sync.collector;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import com.mercury.backend.event.dto.CollectedEvent;
import com.mercury.backend.event.dto.EventSyncResult;
import com.mercury.backend.event.service.EventSyncService;
import com.mercury.backend.external.seoul.SeoulEventPage;
import com.mercury.backend.external.seoul.SeoulEventRow;
import com.mercury.backend.external.seoul.SeoulOpenDataClient;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.sync.domain.SyncCounts;
import com.mercury.backend.sync.domain.SyncType;
import com.mercury.backend.sync.domain.TriggerType;
import com.mercury.backend.sync.dto.IssueData;
import com.mercury.backend.sync.rule.EventRowChecker;
import com.mercury.backend.sync.service.SyncLogService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/*
 * [6.1] 문화행사 수집 EVENT (규칙 6-1 E1~E14, 매일 05:00)
 * 서울시 문화행사(culturalEventInfo) 전체 약 19,580줄을 1,000줄씩 약 20번 받아요 (날짜 조건으로 못 거름)
 *  1) 첫 쪽(1~1000)을 받아 전체 줄 수(list_total_count)를 앎 → 나머지 쪽을 차례로. 쪽마다 실패하면 2번까지 다시
 *  2) 줄마다 EventRowChecker: 책 행사만 남기고(대부분 여기서 빠짐) 점검
 *  3) 받은 줄이 전체의 90%보다 적으면 실패 (중간에 데이터가 비어 온 것 → DB 안 건드림)
 *  4) EventSyncService.apply 한 번 (한 트랜잭션)
 * 어느 쪽이든 3번 다 실패하면 FAILED + DB 그대로 (화면은 어제 행사로 계속)
 * [7.5] 즐겨찾기 알림(NOTI-01)은 여기 말고 PushScheduler가 09:00에 보내요 (새벽 5시에 폰이 울리지 않게)
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EventCollector {

    static final double MIN_RATIO = 0.9;

    private final SeoulOpenDataClient seoulClient;
    private final Retrier retrier;
    private final EventSyncService eventSyncService;
    private final SyncLogService syncLogService;
    private final Clock clock;

    @Async
    public void collectAsync(TriggerType trigger, Long triggeredBy) {
        collect(trigger, triggeredBy);
    }

    public Long collect(TriggerType trigger, Long triggeredBy) {
        Long logId;
        try {
            logId = syncLogService.start(SyncType.EVENT, trigger, triggeredBy);
        } catch (BusinessException e) {
            log.warn("EVENT 수집 건너뜀: 이미 도는 중");
            return null;
        }
        int[] retries = {0};
        int received = 0;
        try {
            int size = SeoulOpenDataClient.EVENT_PAGE_SIZE;
            SeoulEventPage first = retrier.call("서울 문화행사 1~" + size, retries, () -> seoulClient.fetchEventPage(1, size));
            int total = first.totalCount();
            if (total <= 0) {
                throw new IllegalStateException("서울 문화행사 전체 줄 수가 0");
            }

            List<SeoulEventRow> rows = new ArrayList<>(total);
            addRows(rows, first);
            for (int start = size + 1; start <= total; start += size) {
                int s = start;
                int e = Math.min(start + size - 1, total);
                SeoulEventPage page = retrier.call("서울 문화행사 " + s + "~" + e, retries, () -> seoulClient.fetchEventPage(s, e));
                addRows(rows, page);
            }
            received = rows.size();
            if (received < total * MIN_RATIO) {
                throw new IllegalStateException("받은 줄이 너무 적음: " + received + " / " + total);
            }

            LocalDate today = LocalDate.now(clock);
            List<CollectedEvent> events = new ArrayList<>();
            List<IssueData> issues = new ArrayList<>();
            Set<String> seen = new HashSet<>();
            int bookRows = 0, excluded = 0, ended = 0, fixed = 0, duplicated = 0;
            for (SeoulEventRow row : rows) {
                EventRowChecker.Checked c = EventRowChecker.check(row, today);
                if (c.kind() != EventRowChecker.Kind.NOT_BOOK) {
                    bookRows++;
                }
                issues.addAll(c.issues());
                switch (c.kind()) {
                    case EXCLUDED -> excluded++;
                    case ENDED -> ended++;
                    case OK -> {
                        if (!seen.add(c.event().sourceKey())) {
                            duplicated++;                          // 같은 cultcode가 두 번 오면 처음 것만
                            continue;
                        }
                        fixed += c.fixed();
                        events.add(c.event());
                    }
                    default -> { }
                }
            }

            EventSyncResult r = eventSyncService.apply(events, LocalDateTime.now(clock));
            String detail = "저장 " + r.saved() + "건 / 도서관 연결 " + r.matched() + "건 / 연결 안 됨 " + r.unmatched() + "건"
                    + " (도서관 행사 아님 " + r.notNeeded() + " · 새 " + r.inserted() + " · 바뀜 " + r.updated()
                    + " · 관리자 수정이라 건너뜀 " + r.skippedManual() + " · 책 행사 " + bookRows + "/" + received
                    + " · 끝난 행사 " + ended + " · 같은 키 " + duplicated + " · 90일 지나 지움 " + r.deletedOld()
                    + (r.firstRun() ? " · 첫 수집: 알림 보낸 것으로 표시" : "") + ")";
            syncLogService.succeed(logId, new SyncCounts(retries[0], received, r.saved(), fixed, excluded, 0, 0, detail), issues);
            log.info("EVENT 수집 성공: {}", detail);
        } catch (RuntimeException e) {
            String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            log.warn("EVENT 수집 실패: {}", message);
            syncLogService.fail(logId, retries[0], received, message);
        }
        return logId;
    }

    private static void addRows(List<SeoulEventRow> rows, SeoulEventPage page) {
        if (page.rows() != null) {
            rows.addAll(page.rows());
        }
    }
}