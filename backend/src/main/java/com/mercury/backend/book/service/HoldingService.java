package com.mercury.backend.book.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import com.mercury.backend.book.domain.HoldingFetch;
import com.mercury.backend.book.domain.HoldingLibrary;
import com.mercury.backend.book.domain.HoldingSource;
import com.mercury.backend.book.dto.HoldingResponse;
import com.mercury.backend.book.dto.HoldingResponse.HoldingStatus;
import com.mercury.backend.book.repository.HoldingFetchRepository;
import com.mercury.backend.book.repository.HoldingLibraryRepository;
import com.mercury.backend.external.d4l.D4lClient;
import com.mercury.backend.external.nlk.NlkClient;
import com.mercury.backend.library.domain.ExternalSource;
import com.mercury.backend.library.domain.LendingType;
import com.mercury.backend.library.domain.Library;
import com.mercury.backend.library.domain.LibraryStatus;
import com.mercury.backend.library.dto.LibraryOpenInfo;
import com.mercury.backend.library.service.GeoDistance;
import com.mercury.backend.library.service.LibraryLookupService;
import com.mercury.backend.library.service.LibraryQueryService;
import com.mercury.backend.library.service.VisitTimeRule;
import com.mercury.backend.member.service.FavoriteService;
import com.mercury.backend.usage.service.ApiLimitReachedException;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/*
 * [6.5] API-BOOK-05 소장 도서관 (규칙 C1~C8, API 목록 v2 BOOK-05)
 *
 * 흐름
 *   1) 판 = 대표 ISBN + 다른 판 최대 1개 (BookDetailService.editionIsbns)
 *   2) 판마다 × 출처마다(정보나루, 국립중앙) "할 일" 하나
 *      - 오늘 받은 결과가 있으면 캐시 (C2, 외부 API 안 부름)
 *      - 없으면 외부 API를 동시에 부름 (C1). 다 합쳐 8초까지만 기다림 (NFR-03 ④)
 *   3) 성공한 결과만 저장 (C4). 8초 넘음·몫 다 씀·오류는 예전 결과가 있으면 그걸 대신 씀
 *   4) status·checkedAt은 정보나루 쪽으로 정해요. 국립중앙은 1곳이라 실패해도 status를 안 바꾸고 예전 결과만 씀 [제안]
 *   5) 도서관 번호 → 이름·구·거리·지금 열림·즐겨찾기를 붙여서 정렬
 *
 * @Transactional 없음: 외부 API를 기다리는 동안 DB 연결을 붙잡지 않게. 저장은 HoldingWriter가
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HoldingService {

    static final long WAIT_MILLIS = 8_000;        // 8초 넘으면 TIMEOUT (NFR-03 ④)
    static final String NLK_CODE = "NLK";         // library_code_link.source_code (국립중앙 한 줄)

    // 외부 API를 동시에 부를 일꾼. 가상 스레드(Java 21+) = 기다리는 동안 자원을 거의 안 써요
    private static final ExecutorService EXECUTOR = Executors.newVirtualThreadPerTaskExecutor();

    private final BookDetailService bookDetailService;
    private final HoldingFetchRepository fetchRepository;
    private final HoldingLibraryRepository holdingLibraryRepository;
    private final HoldingWriter holdingWriter;
    private final D4lClient d4lClient;
    private final NlkClient nlkClient;
    private final LibraryLookupService libraryLookupService;
    private final LibraryQueryService libraryQueryService;
    private final FavoriteService favoriteService;
    private final Clock clock;

    /* 할 일 하나의 결과. libraryIds = 이번에 쓸 도서관 번호, date = 그 결과를 받은 날 (없으면 null) */
    record Outcome(HoldingStatus status, Set<Long> libraryIds, LocalDate date) {
    }

    /* 할 일 하나: (ISBN, 출처) + 외부 API를 부르는 방법 + 저장돼 있던 결과 */
    private record Task(String isbn13, HoldingSource source, Supplier<Set<Long>> call, HoldingFetch saved) {
    }

    /*
     * [7.1] days·slots 추가: 마법사에서 왔을 때만 와요 (둘 다 없으면 배지 없음, 하나만 오거나 모르는 글자면 400)
     * 외부 API를 부르기 전에 먼저 검사해요 → 잘못된 요청으로 정보나루 몫을 쓰지 않게
     */
    public HoldingResponse getHoldings(String isbn13, Double lat, Double lng, List<String> days, List<String> slots,
            Long memberId) {
        VisitTimeRule.Choice choice = VisitTimeRule.parseOrNull(days, slots);
        List<String> editions = bookDetailService.editionIsbns(isbn13);     // 없는 책이면 여기서 404
        LocalDateTime now = LocalDateTime.now(clock);

        List<Task> tasks = makeTasks(editions);
        Map<Task, Outcome> outcomes = run(tasks, now);

        // status = 정보나루 할 일들 중 가장 나쁜 것 (모두 OK면 OK)
        HoldingStatus status = HoldingStatus.OK;
        Set<Long> libraryIds = new LinkedHashSet<>();
        LocalDate checkedAt = null;
        for (Map.Entry<Task, Outcome> e : outcomes.entrySet()) {
            Outcome o = e.getValue();
            libraryIds.addAll(o.libraryIds());
            if (e.getKey().source() != HoldingSource.D4L) {
                continue;                                 // 국립중앙은 status·날짜에 안 셈 (1곳뿐)
            }
            status = worse(status, o.status());
            if (o.date() != null && (checkedAt == null || o.date().isBefore(checkedAt))) {
                checkedAt = o.date();                     // 여러 결과면 가장 오래된 날짜 (보수적으로)
            }
        }
        return new HoldingResponse(status, checkedAt, editions, toLibraries(libraryIds, lat, lng, choice, memberId));
    }

    /* 판마다 정보나루 + (키·연결이 있으면) 국립중앙 */
    private List<Task> makeTasks(List<String> editions) {
        Map<String, Long> d4lIds = libraryLookupService.confirmedLibraryIds(ExternalSource.D4L);
        Long nlkLibraryId = libraryLookupService.confirmedLibraryIds(ExternalSource.NLK).get(NLK_CODE);
        List<Task> tasks = new ArrayList<>();
        for (String isbn : editions) {
            tasks.add(new Task(isbn, HoldingSource.D4L,
                    () -> toLibraryIds(d4lClient.holdingLibCodes(isbn), d4lIds),
                    fetchRepository.findByIsbn13AndSource(isbn, HoldingSource.D4L).orElse(null)));
            if (nlkLibraryId != null && nlkClient.hasKey()) {
                tasks.add(new Task(isbn, HoldingSource.NLK,
                        () -> nlkClient.hasOfflineCopy(isbn) ? Set.of(nlkLibraryId) : Set.of(),
                        fetchRepository.findByIsbn13AndSource(isbn, HoldingSource.NLK).orElse(null)));
            }
        }
        return tasks;
    }

    /* 정보나루 libCode들 → 우리 도서관 번호 (연결표에 없는 코드는 버림, C3) */
    static Set<Long> toLibraryIds(List<String> libCodes, Map<String, Long> d4lIds) {
        Set<Long> ids = new LinkedHashSet<>();
        for (String code : libCodes) {
            Long id = d4lIds.get(code);
            if (id != null) {
                ids.add(id);
            }
        }
        return ids;
    }

    /* 캐시는 바로, 나머지는 동시에 부르고 8초까지만 기다림 */
    private Map<Task, Outcome> run(List<Task> tasks, LocalDateTime now) {
        LocalDate today = now.toLocalDate();
        Map<Task, Outcome> outcomes = new java.util.LinkedHashMap<>();
        Map<Task, CompletableFuture<Set<Long>>> running = new java.util.LinkedHashMap<>();
        for (Task t : tasks) {
            if (t.saved() != null && t.saved().getFetchedAt().toLocalDate().equals(today)) {
                outcomes.put(t, new Outcome(HoldingStatus.OK, savedIds(t.saved()), today));     // C2 캐시
            } else {
                running.put(t, CompletableFuture.supplyAsync(t.call(), EXECUTOR));
            }
        }

        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(WAIT_MILLIS);
        for (Map.Entry<Task, CompletableFuture<Set<Long>>> e : running.entrySet()) {
            Task t = e.getKey();
            long left = Math.max(0, deadline - System.nanoTime());   // 남은 시간 (다 합쳐 8초)
            try {
                Set<Long> ids = e.getValue().get(left, TimeUnit.NANOSECONDS);
                save(t, ids, now);
                outcomes.put(t, new Outcome(HoldingStatus.OK, ids, today));
            } catch (TimeoutException ex) {
                e.getValue().cancel(true);
                log.warn("소장 조회 8초 넘음 ({} {})", t.source(), t.isbn13());
                outcomes.put(t, fallback(t, HoldingStatus.TIMEOUT));
            } catch (ExecutionException ex) {
                HoldingStatus s = ex.getCause() instanceof ApiLimitReachedException
                        ? HoldingStatus.SERVICE_LIMIT : HoldingStatus.ERROR;
                log.warn("소장 조회 실패 ({} {}): {}", t.source(), t.isbn13(), ex.getCause().getMessage());
                outcomes.put(t, fallback(t, s));
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                outcomes.put(t, fallback(t, HoldingStatus.ERROR));
            }
        }
        return outcomes;
    }

    /* 실패: 예전 결과가 있으면 그 목록과 날짜, 없으면 빈 목록 (C4, [11/23] 결정) */
    private Outcome fallback(Task t, HoldingStatus status) {
        if (t.saved() == null) {
            return new Outcome(status, Set.of(), null);
        }
        return new Outcome(status, savedIds(t.saved()), t.saved().getFetchedAt().toLocalDate());
    }

    private Set<Long> savedIds(HoldingFetch fetch) {
        Set<Long> ids = new LinkedHashSet<>();
        holdingLibraryRepository.findByFetchId(fetch.getId()).stream().map(HoldingLibrary::getLibraryId).forEach(ids::add);
        return ids;
    }

    private void save(Task t, Set<Long> ids, LocalDateTime now) {
        try {
            holdingWriter.replace(t.isbn13(), t.source(), ids, now);
        } catch (DataIntegrityViolationException e) {
            // 같은 책을 두 사람이 동시에 조회하면 한쪽 저장이 UQ에 걸려요. 결과는 이미 손에 있으니 저장만 건너뜀
            log.info("소장 결과 저장 겹침, 건너뜀 ({} {})", t.source(), t.isbn13());
        }
    }

    /* 나쁜 순서: SERVICE_LIMIT(오늘은 다시 해도 같음) > TIMEOUT > ERROR > OK [제안] */
    static HoldingStatus worse(HoldingStatus a, HoldingStatus b) {
        List<HoldingStatus> order = List.of(HoldingStatus.OK, HoldingStatus.ERROR, HoldingStatus.TIMEOUT,
                HoldingStatus.SERVICE_LIMIT);
        return order.indexOf(a) >= order.indexOf(b) ? a : b;
    }

    /* 도서관 번호 → 응답 줄 + 정렬 (위치 있으면 가까운 순·같으면 지금 열린 곳 먼저, 없으면 구 이름 → 도서관 이름) */
    private List<HoldingResponse.Library> toLibraries(Set<Long> ids, Double lat, Double lng,
            VisitTimeRule.Choice choice, Long memberId) {
        List<Library> libraries = libraryLookupService.findActiveByIds(ids);      // 숨김 도서관은 빠짐
        Map<Long, LibraryOpenInfo> open = libraryQueryService.getOpenInfo(libraries);
        Map<Long, List<String>> chosen = choice == null ? Map.of() : libraryQueryService.matchedSlots(libraries, choice);
        Set<Long> favorites = favoriteService.favoriteLibraryIds(memberId);
        boolean hasLocation = lat != null && lng != null;

        List<HoldingResponse.Library> rows = new ArrayList<>();
        for (Library l : libraries) {
            Double km = null;
            if (hasLocation && l.getLat() != null && l.getLng() != null) {
                km = Math.round(GeoDistance.km(lat, lng, l.getLat().doubleValue(), l.getLng().doubleValue()) * 10) / 10.0;
            }
            LibraryOpenInfo info = open.get(l.getId());
            Boolean openAtChosen = choice == null ? null : openAtChosenTime(l, chosen.get(l.getId()));
            boolean visitable = Boolean.TRUE.equals(openAtChosen) && l.getLendingType() == LendingType.LENDABLE;
            rows.add(new HoldingResponse.Library(l.getId(), l.getName(), l.getDistrict().getCode(),
                    l.getDistrict().getName(), km, l.getLendingType(), info == null ? null : info.openNow(),
                    openAtChosen, visitable, favorites.contains(l.getId()), l.getHomepageUrl()));
        }

        Comparator<HoldingResponse.Library> byName = Comparator
                .comparing(HoldingResponse.Library::districtName)
                .thenComparing(HoldingResponse.Library::name);
        if (hasLocation) {
            rows.sort(Comparator
                    .comparing(HoldingResponse.Library::distanceKm, Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparing(r -> !Boolean.TRUE.equals(r.openNow()))        // false(=열림)가 앞
                    .thenComparing(byName));
        } else {
            rows.sort(byName);
        }
        return rows;
    }

    /*
     * [7.1] 고른 시간에 열림 배지: 휴관중 = false, 운영시간 모름 = null(단정 안 함), 아니면 맞은 짝이 있나
     * visitable(= LIB-04 "갈 수 있는 도서관"과 같은 조건)은 여기에 대출 가능(LENDABLE)까지 [제안]
     *   (LIB-04의 "가까운 5곳·고른 구"는 소장 시트에서 화면이 거르니까 시간·대출 조건만 봐요)
     */
    static Boolean openAtChosenTime(Library library, List<String> matched) {
        if (library.getStatus() != LibraryStatus.OPEN) {
            return false;
        }
        return matched == null ? null : !matched.isEmpty();
    }
}
