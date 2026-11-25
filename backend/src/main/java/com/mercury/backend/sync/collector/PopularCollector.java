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
import com.mercury.backend.external.d4l.D4lLoanDoc;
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
 * [6.4] 인기대출 수집 POPULAR (규칙 6-2 P1~P7·P9·P10, 매월 5일 03:00)
 * 서울, startDt = 30일 전, endDt = 어제, 연령 6 × 성별 3 = 18번 부름, 목록마다 상위 100권
 * 순서: 기록 시작 → 18개 다 받기(하나라도 끝내 실패하면 전체 실패) → 줄 점검 → 새 책 카카오 → 한 트랜잭션 반영 → 기록 끝
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PopularCollector {

    static final int KEEP_PER_LIST = 100;

    private final D4lClient d4lClient;
    private final Retrier retrier;
    private final BookPreparer bookPreparer;
    private final PopularitySyncService popularitySyncService;
    private final SyncLogService syncLogService;
    private final Clock clock;

    /* 연령대 → 정보나루 요청 값 (ERD 4-13: 10대 from_age=10&to_age=19, 20~40대 age, 50대 이상 from_age=50, 전체는 안 넣음) */
    static Map<String, String> ageParams(AgeGroup age) {
        return switch (age) {
            case TEENS -> Map.of("from_age", "10", "to_age", "19");
            case TWENTIES -> Map.of("age", "20");
            case THIRTIES -> Map.of("age", "30");
            case FORTIES -> Map.of("age", "40");
            case FIFTIES_PLUS -> Map.of("from_age", "50");
            case ALL -> Map.of();
        };
    }

    /* 성별 → 정보나루 요청 값 (1 = 여, 0 = 남, 전체는 안 넣음) */
    static Map<String, String> genderParams(Gender gender) {
        return switch (gender) {
            case FEMALE -> Map.of("gender", "1");
            case MALE -> Map.of("gender", "0");
            case ALL -> Map.of();
        };
    }

    @Async
    public void collectAsync(TriggerType trigger, Long triggeredBy) {
        collect(trigger, triggeredBy);
    }

    public Long collect(TriggerType trigger, Long triggeredBy) {
        Long logId;
        try {
            logId = syncLogService.start(SyncType.POPULAR, trigger, triggeredBy);
        } catch (BusinessException e) {
            log.warn("POPULAR 수집 건너뜀: 이미 도는 중");
            return null;
        }
        int[] retries = {0};
        int received = 0;
        try {
            LocalDate today = LocalDate.now(clock);
            LocalDate endDt = today.minusDays(1);          // 어제
            LocalDate startDt = today.minusDays(30);       // 30일 전

            List<RankList> lists = new ArrayList<>();
            Map<String, BookCandidate> candidates = new LinkedHashMap<>();
            List<IssueData> issues = new ArrayList<>();
            int excluded = 0;
            int duplicated = 0;

            for (AgeGroup age : AgeGroup.values()) {
                for (Gender gender : Gender.values()) {
                    Map<String, String> params = new LinkedHashMap<>(ageParams(age));
                    params.putAll(genderParams(gender));
                    String label = "정보나루 인기대출(" + age + "·" + gender + ")";
                    List<D4lLoanDoc> docs = retrier.call(label, retries, () -> d4lClient.loanItems(startDt, endDt, params));
                    received += docs.size();
                    if (docs.isEmpty()) {
                        // 18개 목록 중 하나라도 0권이면 이상한 응답으로 보고 전체를 실패로 (지난 달 데이터 유지) [제안]
                        throw new IllegalStateException(label + " 0권");
                    }

                    List<RankList.Rank> ranks = new ArrayList<>();
                    Set<String> seen = new HashSet<>();
                    for (D4lLoanDoc d : docs) {
                        if (ranks.size() >= KEEP_PER_LIST) {
                            break;                                   // 상위 100권만 (P7)
                        }
                        String isbn = d.isbn13() == null ? null : d.isbn13().strip();
                        Integer ranking = D4lBookRules.toInt(d.ranking());
                        Integer loan = D4lBookRules.toInt(d.loanCount());
                        if (!D4lBookRules.validIsbn13(isbn)) {      // P1
                            excluded++;
                            issues.add(new IssueData(IssueType.EXCLUDED, "P1", key(age, gender, d.no()), d.isbn13(), "ISBN 13자리가 아님: " + d.title()));
                            continue;
                        }
                        if (d.no() == null || d.no() < 1 || ranking == null || ranking < 1 || loan == null) {   // P6
                            excluded++;
                            issues.add(new IssueData(IssueType.EXCLUDED, "P6", isbn, d.ranking() + "/" + d.loanCount(), "순위·대출 수가 숫자가 아님"));
                            continue;
                        }
                        if (!seen.add(isbn)) {                       // P2: 같은 목록에 같은 책이면 앞 순위만
                            duplicated++;
                            continue;
                        }
                        ranks.add(new RankList.Rank(d.no(), ranking, isbn, loan));
                        candidates.putIfAbsent(isbn, new BookCandidate(isbn, D4lBookRules.cleanTitle(d.title()),
                                D4lBookRules.cleanAuthors(d.authors()), D4lBookRules.blankToNull(d.publisher()),
                                D4lBookRules.toYear(d.publicationYear()), D4lBookRules.blankToNull(d.classNo()),
                                D4lBookRules.cleanClassName(d.className())));
                    }
                    lists.add(new RankList(ListType.POPULAR, endDt, startDt, age, gender, ranks));
                }
            }

            BookPreparer.Prepared books = bookPreparer.prepare(candidates.values());
            issues.addAll(books.issues());
            PopularitySyncResult result = popularitySyncService.apply(lists, books.newBooks(), books.hints(), LocalDateTime.now(clock));

            String detail = "목록 " + lists.size() + "개 · 순위 " + result.savedRows() + "줄 · 새 책 " + result.newBooks()
                    + "(카카오 못 찾음 " + books.kakaoMissed() + ") · 빈칸 채움 " + result.filledBooks()
                    + " · 같은 책 뺌 " + duplicated + " · 지난 순위 지움 " + result.deletedOld()
                    + " · 기간 " + startDt + "~" + endDt;
            syncLogService.succeed(logId, new SyncCounts(retries[0], received, result.savedRows(), books.kakaoMissed(),
                    excluded, 0, 0, detail), issues);
            log.info("POPULAR 수집 성공: {}", detail);
        } catch (RuntimeException e) {
            String message = FailMessage.of(e);   // 주소 속 API 키는 *** 로 가림 (11/20)
            log.warn("POPULAR 수집 실패: {}", message);
            syncLogService.fail(logId, retries[0], received, message);
        }
        return logId;
    }

    private static String key(AgeGroup age, Gender gender, Integer no) {
        return age + "/" + gender + "/" + no;
    }
}
