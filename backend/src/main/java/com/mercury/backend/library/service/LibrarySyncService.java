package com.mercury.backend.library.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.library.domain.ExternalSource;
import com.mercury.backend.library.domain.Library;
import com.mercury.backend.library.domain.LibraryCodeLink;
import com.mercury.backend.library.domain.LibraryHours;
import com.mercury.backend.library.domain.LibrarySource;
import com.mercury.backend.library.domain.LibraryStatus;
import com.mercury.backend.library.domain.LibraryType;
import com.mercury.backend.library.domain.LinkStatus;
import com.mercury.backend.library.domain.MatchMethod;
import com.mercury.backend.library.domain.ReviewReason;
import com.mercury.backend.library.dto.CollectedLibrary;
import com.mercury.backend.library.dto.HoursData;
import com.mercury.backend.library.dto.LibrarySyncNote;
import com.mercury.backend.library.dto.LibrarySyncResult;
import com.mercury.backend.library.repository.LibraryCodeLinkRepository;
import com.mercury.backend.library.repository.LibraryHoursRepository;
import com.mercury.backend.library.repository.LibraryRepository;

import lombok.RequiredArgsConstructor;
import tools.jackson.databind.json.JsonMapper;

/*
 * [5.2b] 서울 도서관 수집 결과를 library 표들에 반영 (데이터 점검 규칙 1장 R4·R7·R8·R10)
 * library·library_code_link·library_hours는 library 패키지만 만져요 → sync는 이 서비스를 불러요 (패키지 개편안 2장)
 *
 * 한 종류(공공 또는 작은)를 **한 트랜잭션**으로 반영해요.
 * 중간에 오류가 나면 전부 되돌아가서 "반쯤 바뀐 도서관 목록"이 남지 않아요 (규칙 0-3 "실패하면 DB를 건드리지 않음")
 */
@Service
@RequiredArgsConstructor
public class LibrarySyncService {

    private static final double CANDIDATE_RADIUS_KM = 0.05;   // 새 코드 후보: 50m 안 (규칙 D3-1)

    private final LibraryRepository libraryRepository;
    private final LibraryCodeLinkRepository codeLinkRepository;
    private final LibraryHoursRepository hoursRepository;
    private final JsonMapper jsonMapper;

    @Transactional
    public LibrarySyncResult applySeoul(LibraryType type, List<CollectedLibrary> rows, int maxHide, LocalDateTime now) {
        // 1) 필요한 것 한 번에 읽기 (줄마다 DB에 묻지 않게)
        Map<String, LibraryCodeLink> links = new HashMap<>();
        for (LibraryCodeLink link : codeLinkRepository.findAllBySource(ExternalSource.SEOUL)) {
            links.put(link.getSourceCode(), link);
        }
        Map<Long, List<LibraryHours>> hoursByLibrary = hoursRepository.findAllByLibrarySource(LibrarySource.SEOUL).stream()
                .collect(Collectors.groupingBy(h -> h.getLibrary().getId()));
        List<Library> allLibraries = null;   // 새 코드가 나올 때만 읽음 (후보 찾기용)

        int linked = 0, newCodes = 0, changed = 0, updated = 0, hoursChanged = 0, reactivated = 0, parseFail = 0;
        List<LibrarySyncNote> notes = new ArrayList<>();
        Set<String> seen = new HashSet<>();

        for (CollectedLibrary row : rows) {
            seen.add(row.seqNo());
            LibraryCodeLink link = links.get(row.seqNo());
            String extDetail = toExtDetail(row);

            // R4 처음 보는 일련번호 → 후보로만 올림 (도서관은 관리자가 승인할 때 만듦)
            if (link == null) {
                if (allLibraries == null) {
                    allLibraries = libraryRepository.findAll();
                }
                Candidate candidate = findCandidate(row, allLibraries);
                LibraryCodeLink created = LibraryCodeLink.newSeoulCode(row.seqNo(), candidate.method(), row.name(),
                        row.address(), row.lat(), row.lng(), extDetail, now);
                codeLinkRepository.save(created);
                links.put(row.seqNo(), created);
                newCodes++;
                notes.add(new LibrarySyncNote("R4", row.seqNo(), row.name(),
                        "새 일련번호(관리자 확인 필요)" + candidate.describe()));
                continue;
            }
            // R4 REJECTED = 사람이 "연결 안 함"으로 정한 코드 → 무시
            if (link.getStatus() == LinkStatus.REJECTED) {
                continue;
            }

            // 지키는 칸 중 ext_detail에 든 것(구·전화·홈페이지)은 지난번 JSON과 비교 (11/20)
            List<String> detailChanges = changedDetailFields(readDetail(link.getExtDetail()), row);
            List<String> changedFields = link.recordSeen(row.name(), row.address(), row.lat(), row.lng(),
                    extDetail, detailChanges, now);

            // 아직 후보(SUGGESTED)면 ext_*만 갱신하고 끝 (관리자 승인 대기)
            Library library = link.getLibrary();
            if (link.getStatus() != LinkStatus.CONFIRMED || library == null) {
                continue;
            }
            // M1: 정보나루·수동 출처 도서관은 서울 수집이 안 건드림
            if (library.getSource() != LibrarySource.SEOUL) {
                continue;
            }
            linked++;

            if (!changedFields.isEmpty()) {
                changed++;
                notes.add(new LibrarySyncNote("R4", row.seqNo(), row.name() + " / " + row.address(),
                        "서울 데이터 " + String.join("·", changedFields) + " 변경 → 관리자 확인 (도서관 " + library.getId() + ")"));
            }

            // R10 되돌리기: 지난번에 사라져서 숨겼던 도서관이 다시 나옴
            if (link.getReviewReason() == ReviewReason.MISSING) {
                link.clearMissing();
                if (!library.isActive()) {
                    library.showBySync();
                    reactivated++;
                    notes.add(new LibrarySyncNote("R10", row.seqNo(), row.name(),
                            "서울 목록에 다시 나와서 다시 보이게 함 (도서관 " + library.getId() + ")"));
                }
            }

            // 덮어쓰는 칸 (규칙 1-1). 전화·홈페이지는 11/20부터 지키는 칸이라 안 넘김
            boolean rowUpdated = library.applySeoulValues(row.hoursRaw(), row.closedRaw(), row.status(),
                    row.libraryType());
            
            // 파싱 결과 칸: 관리자가 직접 넣은 도서관(hours_manual)은 안 건드림 (규칙 1-1 조건부)
            if (!library.isHoursManual()) {
                rowUpdated |= library.applyParsedHours(row.hoursParseOk(), row.closedWeekdays(),
                        row.closedOnHoliday(), row.closedNthRule());
                List<LibraryHours> current = hoursByLibrary.getOrDefault(library.getId(), List.of());
                if (!sameHours(current, row.hours())) {
                    replaceHours(library, current, row.hours());
                    hoursChanged++;
                    rowUpdated = true;
                }
                if (row.status() == LibraryStatus.OPEN && !row.hoursParseOk()) {   // R7 실패 (휴관중은 안 셈)
                    parseFail++;
                    notes.add(new LibrarySyncNote("R7", row.seqNo(), row.hoursRaw(),
                            "운영시간 해석 실패: " + row.hoursFailMemo() + " (도서관 " + library.getId() + ", 관리자 입력 필요)"));
                }
            }
            if (rowUpdated) {
                updated++;
            }
        }

        // R10: 지난번까지 연결돼 있었는데 이번에 안 나온 일련번호 → 도서관 숨김 (같은 종류만: 공공 수집이면 공공만)
        // 먼저 숨길 곳을 다 모아서 세어 봐요. maxHide보다 많으면 서울 쪽 형식이 바뀌어 줄이 무더기로 빠졌을 수 있으니
        // 숨기지 않고 예외 → 이 트랜잭션 전체가 되돌아가고 수집은 FAILED로 남아요 (#55 리뷰, 규칙 1-3 안전장치)
        List<LibraryCodeLink> missing = new ArrayList<>();
        for (LibraryCodeLink link : links.values()) {
            Library library = link.getLibrary();
            if (link.getStatus() != LinkStatus.CONFIRMED || library == null || seen.contains(link.getSourceCode())) {
                continue;
            }
            if (library.getSource() != LibrarySource.SEOUL || library.getLibraryType() != type || !library.isActive()) {
                continue;
            }
            missing.add(link);
        }
        if (missing.size() > maxHide) {
            throw new IllegalStateException("숨길 도서관이 " + missing.size() + "곳이라 반영 안 함 (한 번에 " + maxHide
                    + "곳까지). 서울 응답 형식이 바뀌었는지 확인");
        }
        int deactivated = 0;
        for (LibraryCodeLink link : missing) {
            Library library = link.getLibrary();
            library.hideBySync();
            link.markMissing();
            deactivated++;
            notes.add(new LibrarySyncNote("R10", link.getSourceCode(), library.getName(),
                    "서울 목록에 안 나와서 숨김 (도서관 " + library.getId() + ")"));
        }

        return new LibrarySyncResult(linked, newCodes, changed, updated, hoursChanged, deactivated, reactivated,
                parseFail, notes);
    }

    /* 지금 DB의 구간과 새 구간이 같은가 (순서 상관없이 요일·순번·시각 비교) */
    private static boolean sameHours(List<LibraryHours> current, List<HoursData> next) {
        Set<String> a = current.stream()
                .map(h -> key(h.getWeekday(), h.getPeriod(), h.getOpenTime().toString(), h.getCloseTime().toString()))
                .collect(Collectors.toSet());
        Set<String> b = next.stream()
                .map(h -> key(h.weekday(), h.period(), h.openTime().toString(), h.closeTime().toString()))
                .collect(Collectors.toSet());
        return a.size() == current.size() && b.size() == next.size() && a.equals(b);
    }

    private static String key(int weekday, int period, String open, String close) {
        return weekday + "/" + period + "/" + open + "/" + close;
    }

    /*
     * 그 도서관의 구간을 지우고 새로 넣기 (안내서 5장 방식)
     * deleteAllInBatch = DELETE 문을 **바로** 보냄. 그냥 deleteAll을 쓰면 JPA가 INSERT를 먼저 보내서
     * (library_id, weekday, period) 중복 오류가 날 수 있어요
     */
    private void replaceHours(Library library, List<LibraryHours> current, List<HoursData> next) {
        if (!current.isEmpty()) {
            hoursRepository.deleteAllInBatch(current);
        }
        hoursRepository.saveAll(next.stream()
                .sorted(Comparator.comparingInt(HoursData::weekday).thenComparingInt(HoursData::period))
                .map(h -> new LibraryHours(library, h.weekday(), h.period(), h.openTime(), h.closeTime()))
                .toList());
    }

    /* ext_detail JSON (ERD 4-6 예시와 같은 키, 값은 R5·R9 보정 뒤) */
    private String toExtDetail(CollectedLibrary row) {
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("phone", row.phone());
        detail.put("homepage", row.homepageUrl());
        detail.put("hours", row.hoursRaw());
        detail.put("closed", row.closedRaw());
        detail.put("libraryType", row.libraryType().name());
        detail.put("districtCode", row.districtCode());
        return jsonMapper.writeValueAsString(detail);
    }

        /* 지난번 ext_detail JSON → Map. 없으면(처음 수집) 빈 Map */
    @SuppressWarnings("unchecked")
    private Map<String, Object> readDetail(String extDetail) {
        if (extDetail == null || extDetail.isBlank()) {
            return Map.of();
        }
        return jsonMapper.readValue(extDetail, Map.class);
    }

    /*
     * ext_detail 안의 지키는 칸(구·전화·홈페이지)이 지난번과 달라졌나 (11/20)
     * 비교 대상 = 지난번에 받은 서울 원본(ext_detail). 우리가 고친 library 값과 비교하지 않아요
     *  → 서울이 같은 (틀린) 값을 계속 보내면 알림 없음, 서울 값이 바뀔 때만 한 번 CHANGED
     * 지난번 JSON에 그 키가 없으면(처음 수집·옛 형식) 비교하지 않아요
     */
    static List<String> changedDetailFields(Map<String, Object> prev, CollectedLibrary row) {
        List<String> changed = new ArrayList<>();
        if (differs(prev, "districtCode", row.districtCode())) {
            changed.add("구");
        }
        if (differs(prev, "phone", row.phone())) {
            changed.add("전화");
        }
        if (differs(prev, "homepage", row.homepageUrl())) {
            changed.add("홈페이지");
        }
        return changed;
    }

    private static boolean differs(Map<String, Object> prev, String key, String now) {
        if (!prev.containsKey(key)) {
            return false;
        }
        Object before = prev.get(key);
        return !Objects.equals(before == null ? null : before.toString(), now);
    }

    /*
     * 새 일련번호의 "비슷한 우리 도서관" 찾기 (규칙 D3-1을 줄인 것) [제안]
     *  ① 같은 구 + 정리한 이름이 같음 → NAME
     *  ② 50m 안 가장 가까운 도서관 → COORD
     *  ③ 없음 → MANUAL (사람이 직접)
     * 결과는 사유 글자에만 적어요. library_id는 비워 둠: 그 도서관엔 이미 서울 연결이 있을 수 있어서
     * (UQ(library_id, source) 때문에 같은 도서관에 SEOUL 줄을 두 개 못 붙임)
     */
    private Candidate findCandidate(CollectedLibrary row, List<Library> libraries) {
        String name = normalizeName(row.name());
        for (Library library : libraries) {
            if (library.getDistrict().getCode().equals(row.districtCode()) && normalizeName(library.getName()).equals(name)) {
                return new Candidate(MatchMethod.NAME, library);
            }
        }
        if (row.lat() != null && row.lng() != null) {
            Library nearest = null;
            double best = CANDIDATE_RADIUS_KM;
            for (Library library : libraries) {
                if (library.getLat() == null || library.getLng() == null) {
                    continue;
                }
                double km = GeoDistance.km(row.lat().doubleValue(), row.lng().doubleValue(),
                        library.getLat().doubleValue(), library.getLng().doubleValue());
                if (km <= best) {
                    best = km;
                    nearest = library;
                }
            }
            if (nearest != null) {
                return new Candidate(MatchMethod.COORD, nearest);
            }
        }
        return new Candidate(MatchMethod.MANUAL, null);
    }

    /* 이름 정리: 괄호 안·공백·구립·시립·작은도서관·도서관 지우기 (규칙 D3-1) */
    static String normalizeName(String name) {
        if (name == null) {
            return "";
        }
        return name.replaceAll("\\([^)]*\\)", "")
                .replaceAll("\\s", "")
                .replace("구립", "")
                .replace("시립", "")
                .replace("작은도서관", "")
                .replace("도서관", "");
    }

    private record Candidate(MatchMethod method, Library library) {
        String describe() {
            if (library == null) {
                return ", 비슷한 도서관 없음";
            }
            String how = method == MatchMethod.NAME ? "같은 이름" : "50m 안";
            return ", 후보: " + library.getId() + " " + library.getName() + " (" + how + ")";
        }
    }
}