package com.mercury.backend.library.domain;

import java.util.List;
import java.util.Map;

/*
 * [6.5] 옆 구 표 (COMMON-02 adjacent, 소장 시트 [옆 구도 보기], [11/23] 결정)
 * DB 표 없이 코드 안에 둬요(25개 구라 바뀔 일이 거의 없음)
 * 기준: 땅으로 붙은 구만 (한강 건너는 다리는 안 셈) [제안·추정: 지도를 보고 확인 필요]
 * 코드는 seed 01_district.sql과 같아요. 표가 양쪽으로 맞는지(A 옆에 B면 B 옆에 A)는 DistrictAdjacencyTest가 확인해요
 */
public final class DistrictAdjacency {

    private DistrictAdjacency() {
    }

    private static final Map<String, List<String>> ADJACENT = Map.ofEntries(
            // 한강 남쪽
            Map.entry("0001", List.of("0002")),                                   // 강서: 양천
            Map.entry("0002", List.of("0001", "0003", "0025")),                   // 양천: 강서·영등포·구로
            Map.entry("0003", List.of("0002", "0004", "0005", "0025")),           // 영등포: 양천·동작·관악·구로
            Map.entry("0004", List.of("0003", "0005", "0007")),                   // 동작: 영등포·관악·서초
            Map.entry("0005", List.of("0003", "0004", "0006", "0007", "0025")),   // 관악: 영등포·동작·금천·서초·구로
            Map.entry("0006", List.of("0005", "0025")),                           // 금천: 관악·구로
            Map.entry("0007", List.of("0004", "0005", "0008")),                   // 서초: 동작·관악·강남
            Map.entry("0008", List.of("0007", "0009")),                           // 강남: 서초·송파
            Map.entry("0009", List.of("0008", "0010")),                           // 송파: 강남·강동
            Map.entry("0010", List.of("0009")),                                   // 강동: 송파
            Map.entry("0025", List.of("0002", "0003", "0005", "0006")),           // 구로: 양천·영등포·관악·금천
            // 한강 북쪽
            Map.entry("0011", List.of("0012", "0014", "0016")),                   // 마포: 용산·서대문·은평
            Map.entry("0012", List.of("0011", "0013", "0015")),                   // 용산: 마포·성동·중구
            Map.entry("0013", List.of("0012", "0015", "0018", "0024")),           // 성동: 용산·중구·동대문·광진
            Map.entry("0014", List.of("0011", "0015", "0016", "0017")),           // 서대문: 마포·중구·은평·종로
            Map.entry("0015", List.of("0012", "0013", "0014", "0017", "0018")),   // 중구: 용산·성동·서대문·종로·동대문
            Map.entry("0016", List.of("0011", "0014", "0017")),                   // 은평: 마포·서대문·종로
            Map.entry("0017", List.of("0014", "0015", "0016", "0018", "0019")),   // 종로: 서대문·중구·은평·동대문·성북
            Map.entry("0018", List.of("0013", "0015", "0017", "0019", "0020", "0024")), // 동대문: 성동·중구·종로·성북·중랑·광진
            Map.entry("0019", List.of("0017", "0018", "0020", "0021", "0022")),   // 성북: 종로·동대문·중랑·강북·노원
            Map.entry("0020", List.of("0018", "0019", "0022", "0024")),           // 중랑: 동대문·성북·노원·광진
            Map.entry("0021", List.of("0019", "0022", "0023")),                   // 강북: 성북·노원·도봉
            Map.entry("0022", List.of("0019", "0020", "0021", "0023")),           // 노원: 성북·중랑·강북·도봉
            Map.entry("0023", List.of("0021", "0022")),                           // 도봉: 강북·노원
            Map.entry("0024", List.of("0013", "0018", "0020")));                  // 광진: 성동·동대문·중랑

    /* 이 구의 옆 구 코드들. 모르는 코드면 빈 목록 */
    public static List<String> of(String code) {
        return ADJACENT.getOrDefault(code, List.of());
    }

    /* 표에 있는 구 코드 전부 (테스트용) */
    static Map<String, List<String>> all() {
        return ADJACENT;
    }
}
