package com.mercury.backend.event.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.mercury.backend.event.domain.MatchStatus;
import com.mercury.backend.library.domain.Library;
import com.mercury.backend.library.service.GeoDistance;

/*
 * [6.1] 행사 ↔ 도서관 연결 (규칙 E6). 위에서부터 보고 처음 맞는 줄에서 멈춰요
 *  ① 장소(PLACE)에 우리 도서관 이름이 들어 있음 → 그 도서관 (여러 개면 가장 긴 이름)  → MATCHED
 *  ② 아니면 행사 좌표 100m 안 가장 가까운 도서관                                   → MATCHED
 *     [11/22 수정] 장소나 제목에 '도서관'이 있을 때만 ②를 써요
 *     (첫 실제 수집에서 서울책보고·마포아트센터 행사가 바로 옆 도서관에 잘못 붙었음)
 *  ③ 둘 다 실패했는데 장소나 제목에 '도서관'이 있음 → 관리자가 연결해 줘야 함       → UNMATCHED
 *  ④ '도서관'도 없음 (서점·문화센터 행사 등)                                         → NOT_NEEDED
 * 띄어쓰기는 지우고 비교 ("강남 도서관" = "강남도서관")
 * [제안] 이름이 4글자보다 짧은 곳(예: 책쉼터)은 ①에서 안 씀 → 다른 낱말 속에 우연히 들어가는 것 막기
 * 같은 이름이 두 곳 이상이면(서울에 28개 이름, 예: 해오름작은도서관 2곳) 행사 좌표에서 더 가까운 곳.
 *   좌표가 없으면 어느 곳인지 알 수 없으니 ①에서 연결하지 않음 → ③ UNMATCHED (관리자가 고름)
 * DB를 안 쓰는 보통 클래스라 단위 테스트가 쉬워요 (EventSyncService가 도서관 목록을 넘겨 줌)
 */
public class EventLibraryMatcher {

    static final double NEAR_KM = 0.1;          // 100m
    static final int MIN_NAME_LENGTH = 4;

    /* 연결 결과: library는 MATCHED일 때만 있어요 */
    public record Match(Library library, MatchStatus status) {
    }

    private record Named(Library library, String squashedName) {
    }

    private final List<Named> named = new ArrayList<>();
    private final List<Library> withCoords = new ArrayList<>();

    public EventLibraryMatcher(List<Library> libraries) {
        for (Library library : libraries) {
            String name = squash(library.getName());
            if (name.length() >= MIN_NAME_LENGTH) {
                named.add(new Named(library, name));
            }
            if (library.getLat() != null && library.getLng() != null) {
                withCoords.add(library);
            }
        }
        // 긴 이름부터 → 처음 맞은 길이가 '가장 긴 이름' (예: "개포하늘꿈도서관"이 "개포도서관"보다 먼저)
        named.sort(Comparator.comparingInt((Named n) -> n.squashedName().length()).reversed()
                .thenComparing(n -> n.library().getId()));
    }

    /*
     * title: 행사 제목. 이름 찾기(①)에는 안 쓰고 '도서관'이 들어 있는지만 봐요
     *   예) 제목 "[역삼푸른솔도서관] 작가와의 만남", 장소 "강남구 1인가구 커뮤니티센터"
     *       → 장소엔 도서관 이름이 없지만 제목에 '도서관'이 있어서 ②(좌표)로 연결
     *   예) 제목 "[서울책보고] 큐레이션 토크", 장소 "서울책보고 라운지"
     *       → 어디에도 '도서관'이 없으니 ②를 건너뛰고 ④ NOT_NEEDED
     */
    public Match match(String title, String placeRaw, BigDecimal lat, BigDecimal lng) {
        String place = squash(placeRaw);
        boolean saysLibrary = place.contains("도서관") || squash(title).contains("도서관");

        // ① 이름
        if (!place.isEmpty()) {
            List<Library> sameLength = new ArrayList<>();
            int foundLength = -1;
            for (Named n : named) {
                if (foundLength > 0 && n.squashedName().length() < foundLength) {
                    break;                                       // 더 짧은 이름은 볼 필요 없음
                }
                if (place.contains(n.squashedName())) {
                    foundLength = n.squashedName().length();
                    sameLength.add(n.library());
                }
            }
            Library picked = pick(sameLength, lat, lng);
            if (picked != null) {
                return new Match(picked, MatchStatus.MATCHED);
            }
        }

        // ② 100m 안 가장 가까운 도서관 ('도서관'이라는 말이 있을 때만)
        if (saysLibrary && lat != null && lng != null) {
            Library nearest = null;
            double best = NEAR_KM;
            for (Library library : withCoords) {
                double km = GeoDistance.km(lat.doubleValue(), lng.doubleValue(),
                        library.getLat().doubleValue(), library.getLng().doubleValue());
                if (km <= best) {
                    best = km;
                    nearest = library;
                }
            }
            if (nearest != null) {
                return new Match(nearest, MatchStatus.MATCHED);
            }
        }

        // ③ / ④
        return new Match(null, saysLibrary ? MatchStatus.UNMATCHED : MatchStatus.NOT_NEEDED);
    }

    /*
     * 이름이 맞은 도서관 중 하나 고르기. 없으면 null
     * 한 곳이면 그곳. 여럿(같은 길이)이면 행사 좌표에서 가까운 곳, 좌표가 없으면 null (잘못 연결하는 것보다 관리자에게)
     */
    private static Library pick(List<Library> candidates, BigDecimal lat, BigDecimal lng) {
        if (candidates.isEmpty()) {
            return null;
        }
        if (candidates.size() == 1) {
            return candidates.get(0);
        }
        if (lat == null || lng == null) {
            return null;
        }
        Library best = null;
        double bestKm = Double.MAX_VALUE;
        for (Library library : candidates) {
            if (library.getLat() == null || library.getLng() == null) {
                continue;
            }
            double km = GeoDistance.km(lat.doubleValue(), lng.doubleValue(),
                    library.getLat().doubleValue(), library.getLng().doubleValue());
            if (km < bestKm) {
                bestKm = km;
                best = library;
            }
        }
        return best;
    }

    private static String squash(String s) {
        return s == null ? "" : s.replaceAll("\\s+", "");
    }
}
