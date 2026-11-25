package com.mercury.backend.sync.collector;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import com.mercury.backend.book.domain.ListType;
import com.mercury.backend.book.dto.PopularitySyncResult;
import com.mercury.backend.book.dto.RankList;
import com.mercury.backend.book.service.PopularitySyncService;
import com.mercury.backend.external.d4l.D4lClient;
import com.mercury.backend.external.d4l.D4lTrendDay;
import com.mercury.backend.external.d4l.D4lTrendDoc;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.member.domain.AgeGroup;
import com.mercury.backend.member.domain.Gender;
import com.mercury.backend.sync.domain.IssueType;
import com.mercury.backend.sync.domain.SyncCounts;
import com.mercury.backend.sync.domain.SyncType;
import com.mercury.backend.sync.domain.TriggerType;
import com.mercury.backend.sync.dto.IssueData;
import com.mercury.backend.sync.rule.D4lBookRules;
import com.mercury.backend.sync.service.SyncLogService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/*
 * [6.4] 대출 급상승 수집 TRENDING (규칙 6-2 P8·P9, 매일 03:30)
 * hotTrend?searchDt=어제 → 최근 3일치, 하루 최대 5권. 전국. 하루치마다 한 묶음(base_date = 응답 date)
 * 책이 없는 날(오늘 날짜는 자주 비어서 옴)은 건너뜀 → 그날 예전 데이터를 지우지 않아요
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TrendingCollector {

    private final D4lClient d4lClient;
    private final Retrier retrier;
    private final BookPreparer bookPreparer;
    private final PopularitySyncService popularitySyncService;
    private final SyncLogService syncLogService;
    private final Clock clock;

    @Async
    public void collectAsync(TriggerType trigger, Long triggeredBy) {
        collect(trigger, triggeredBy);
    }

    public Long collect(TriggerType trigger, Long triggeredBy) {
        Long logId;
        try {
            logId = syncLogService.start(SyncType.TRENDING, trigger, triggeredBy);
        } catch (BusinessException e) {
            log.warn("TRENDING 수집 건너뜀: 이미 도는 중");
            return null;
        }
        int[] retries = {0};
        int received = 0;
        try {
            LocalDate searchDt = LocalDate.now(clock).minusDays(1);   // 어제 (오늘로 부르면 오늘 것은 안 나옴, ERD v5)
            List<D4lTrendDay> days = retrier.call("정보나루 급상승", retries, () -> d4lClient.hotTrend(searchDt));

            List<RankList> lists = new ArrayList<>();
            Map<String, BookCandidate> candidates = new LinkedHashMap<>();
            List<IssueData> issues = new ArrayList<>();
            int excluded = 0;
            for (D4lTrendDay day : days) {
                received += day.docs().size();
                List<RankList.Rank> ranks = new ArrayList<>();
                Set<String> seen = new HashSet<>();
                int seq = 0;
                for (D4lTrendDoc d : day.docs()) {
                    String isbn = d.isbn13() == null ? null : d.isbn13().strip();
                    if (!D4lBookRules.validIsbn13(isbn)) {
                        excluded++;
                        issues.add(new IssueData(IssueType.EXCLUDED, "P1", day.date() + "/" + d.no(), d.isbn13(), "ISBN 13자리가 아님: " + d.title()));
                        continue;
                    }
                    if (d.baseWeekRank() == null || d.baseWeekRank() < 1) {
                        excluded++;
                        issues.add(new IssueData(IssueType.EXCLUDED, "P6", isbn, String.valueOf(d.baseWeekRank()), "순위가 숫자가 아님"));
                        continue;
                    }
                    if (!seen.add(isbn)) {
                        continue;                                      // P2
                    }
                    seq++;                                             // P8: 그날 안에서 받은 순서 1~5
                    ranks.add(new RankList.Rank(seq, d.baseWeekRank(), isbn, null));
                    candidates.putIfAbsent(isbn, new BookCandidate(isbn, D4lBookRules.cleanTitle(d.title()),
                            D4lBookRules.cleanAuthors(d.authors()), D4lBookRules.blankToNull(d.publisher()),
                            D4lBookRules.toYear(d.publicationYear()), D4lBookRules.blankToNull(d.classNo()),
                            D4lBookRules.cleanClassName(d.className())));
                }
                if (!ranks.isEmpty()) {
                    lists.add(new RankList(ListType.TRENDING, day.date(), null, AgeGroup.ALL, Gender.ALL, ranks));
                }
            }
            if (lists.isEmpty()) {
                throw new IllegalStateException("급상승 3일치가 모두 비어 있음");   // [제안] 지난 데이터 유지
            }

            BookPreparer.Prepared books = bookPreparer.prepare(candidates.values());
            issues.addAll(books.issues());
            PopularitySyncResult result = popularitySyncService.apply(lists, books.newBooks(), books.hints(), LocalDateTime.now(clock));

            String detail = "날짜 " + lists.stream().map(l -> l.baseDate().toString()).toList()
                    + " · 순위 " + result.savedRows() + "줄 · 새 책 " + result.newBooks()
                    + "(카카오 못 찾음 " + books.kakaoMissed() + ") · 지난 순위 지움 " + result.deletedOld();
            syncLogService.succeed(logId, new SyncCounts(retries[0], received, result.savedRows(), books.kakaoMissed(),
                    excluded, 0, 0, detail), issues);
            log.info("TRENDING 수집 성공: {}", detail);
        } catch (RuntimeException e) {
            String message = FailMessage.of(e);   // 주소 속 API 키는 *** 로 가림 (11/20)
            log.warn("TRENDING 수집 실패: {}", message);
            syncLogService.fail(logId, retries[0], received, message);
        }
        return logId;
    }
}
