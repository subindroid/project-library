package com.mercury.backend.sync.collector;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import com.mercury.backend.external.seoul.SeoulLibraryRow;
import com.mercury.backend.external.seoul.SeoulLibraryService;
import com.mercury.backend.external.seoul.SeoulOpenDataClient;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.library.domain.LibraryType;
import com.mercury.backend.library.dto.CollectedLibrary;
import com.mercury.backend.library.dto.LibrarySyncNote;
import com.mercury.backend.library.dto.LibrarySyncResult;
import com.mercury.backend.library.service.LibrarySyncService;
import com.mercury.backend.sync.domain.IssueType;
import com.mercury.backend.sync.domain.SyncCounts;
import com.mercury.backend.sync.domain.SyncType;
import com.mercury.backend.sync.domain.TriggerType;
import com.mercury.backend.sync.dto.IssueData;
import com.mercury.backend.sync.rule.SeoulLibraryRowChecker;
import com.mercury.backend.sync.service.SyncLogService;

import lombok.extern.slf4j.Slf4j;

/*
 * [5.2b] 서울 공공·작은도서관 수집 (DATA-01·02, 데이터 점검 규칙 1장)
 * 순서: 기록 시작(RUNNING) → 받기(60초, 2번 재시도) → 안전장치 → 줄마다 점검(R1~R9) → 반영(R4·R10) → 기록 끝
 * 어디서든 실패하면 도서관 표는 그대로, 기록만 FAILED (규칙 0-3)
 */
@Slf4j
@Component
public class LibraryCollector {

    static final int MAX_RETRY = 2;                 // 처음 1번 + 다시 2번 = 최대 3번 (10/29 결정)
    static final double MIN_RATIO = 0.9;            // 지난번 성공 건수의 90% 밑이면 실패 (규칙 1-3)

    private final SeoulOpenDataClient seoulClient;
    private final SeoulLibraryRowChecker checker;
    private final LibrarySyncService librarySyncService;
    private final SyncLogService syncLogService;
    private final Clock clock;
    private final long retryWaitMillis;
    private final int maxHide;                     // 한 번에 숨길 수 있는 도서관 수 (넘으면 실패, #55 리뷰)

    public LibraryCollector(SeoulOpenDataClient seoulClient, SeoulLibraryRowChecker checker,
            LibrarySyncService librarySyncService, SyncLogService syncLogService, Clock clock,
            @Value("${sync.retry-wait-ms:5000}") long retryWaitMillis,
            @Value("${sync.library.max-hide:10}") int maxHide) {
        this.seoulClient = seoulClient;
        this.checker = checker;
        this.librarySyncService = librarySyncService;
        this.syncLogService = syncLogService;
        this.clock = clock;
        this.retryWaitMillis = retryWaitMillis;
        this.maxHide = maxHide;
    }

    /* 공공 → 작은 차례로 (스케줄러·관리자 버튼이 부름). 하나가 실패해도 다음 것은 해요 */
    public void collectAll(TriggerType trigger, Long triggeredBy) {
        collect(SyncType.LIBRARY_PUBLIC, trigger, triggeredBy);
        collect(SyncType.LIBRARY_SMALL, trigger, triggeredBy);
    }

    /* 관리자 버튼용: 뒤에서 돌림(@Async). 부른 쪽은 바로 202로 답해요 (API-ADM-04) */
    @Async
    public void collectAllAsync(TriggerType trigger, Long triggeredBy) {
        collectAll(trigger, triggeredBy);
    }

    /* 한 종류 수집. 기록 번호를 돌려줌(이미 도는 중이면 null) */
    public Long collect(SyncType type, TriggerType trigger, Long triggeredBy) {
        Long logId;
        try {
            logId = syncLogService.start(type, trigger, triggeredBy);
        } catch (BusinessException e) {
            log.warn("{} 수집 건너뜀: 이미 도는 중", type);
            return null;
        }

        int[] retries = {0};
        int received = 0;
        try {
            // 1) 받기 (60초 제한은 SeoulOpenDataClient, 재시도는 여기서)
            List<SeoulLibraryRow> rows = fetchWithRetry(serviceOf(type), retries);
            received = rows.size();

            // 2) 안전장치: 지난번보다 크게 줄었으면 반영 안 함 (규칙 1-3)
            Integer last = syncLogService.lastSuccessReceived(type);
            if (last != null && received < last * MIN_RATIO) {
                throw new IllegalStateException("받은 건수가 지난번보다 크게 줄었어요 (" + last + " → " + received + ")");
            }

            // 3) 줄마다 점검 (R1~R3, R5~R9)
            List<CollectedLibrary> data = new ArrayList<>();
            List<IssueData> issues = new ArrayList<>();
            int excluded = 0;
            int fixed = 0;
            for (SeoulLibraryRow row : rows) {
                SeoulLibraryRowChecker.Checked checked = checker.check(row);
                issues.addAll(checked.issues());
                if (checked.excluded()) {
                    excluded++;
                    continue;
                }
                if (checked.fixed()) {
                    fixed++;
                }
                data.add(checked.data());
            }

            // 4) 반영 (R4·R7·R10). 한 트랜잭션. 숨길 곳이 maxHide(기본 10)보다 많으면 예외 → 전부 되돌림
            LibrarySyncResult result = librarySyncService.applySeoul(libraryTypeOf(type), data, maxHide, LocalDateTime.now(clock));
            for (LibrarySyncNote note : result.notes()) {
                issues.add(new IssueData(IssueType.FIXED, note.ruleCode(), note.targetKey(), note.rawValue(), note.reason()));
            }

            // 5) 기록 끝
            String detail = "연결 " + result.linked() + " · 바뀐 도서관 " + result.updated()
                    + "(운영시간 " + result.hoursChanged() + ") · 새 코드 " + result.newCodes()
                    + " · 이름·주소·좌표 변경 " + result.changed() + " · 숨김 " + result.deactivated()
                    + " · 다시 보임 " + result.reactivated();
            syncLogService.succeed(logId, new SyncCounts(retries[0], received, data.size(), fixed, excluded,
                    result.deactivated(), result.parseFail(), detail), issues);
            log.info("{} 수집 성공: 받음 {}, 제외 {}, {}", type, received, excluded, detail);
        } catch (RuntimeException e) {
            String message = messageOf(e);
            log.warn("{} 수집 실패: {}", type, message);
            syncLogService.fail(logId, retries[0], received, message);
        }
        return logId;
    }

    /* 실패하면 retryWaitMillis 쉬고 다시. 다시 부른 횟수는 retries[0]에 더함 */
    private List<SeoulLibraryRow> fetchWithRetry(SeoulLibraryService service, int[] retries) {
        for (int attempt = 0; ; attempt++) {
            try {
                return seoulClient.fetchAll(service);
            } catch (BusinessException e) {          // 응답 없음·오류 코드·건수 다름 (키가 비었으면 IllegalStateException이라 다시 안 함)
                if (attempt >= MAX_RETRY) {
                    throw new IllegalStateException("서울 " + service + " 받기 실패 (" + (attempt + 1) + "번 시도)");
                }
                retries[0]++;
                sleep();
            }
        }
    }

    private void sleep() {
        try {
            Thread.sleep(retryWaitMillis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR);
        }
    }

    private static SeoulLibraryService serviceOf(SyncType type) {
        return type == SyncType.LIBRARY_PUBLIC ? SeoulLibraryService.PUBLIC : SeoulLibraryService.SMALL;
    }

    private static LibraryType libraryTypeOf(SyncType type) {
        return type == SyncType.LIBRARY_PUBLIC ? LibraryType.PUBLIC : LibraryType.SMALL;
    }

    /* 기록에 남길 실패 원인. 키가 들어갈 수 있는 주소는 클라이언트가 이미 지워서 보냄 */
    private static String messageOf(RuntimeException e) {
        String message = e.getMessage();
        return message == null ? e.getClass().getSimpleName() : message;
    }
}