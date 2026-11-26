package com.mercury.backend.library.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import com.mercury.backend.event.dto.EventItemResponse;
import com.mercury.backend.event.service.EventQueryService;
import com.mercury.backend.global.common.ApiResponse;
import com.mercury.backend.global.common.PageResponse;
import com.mercury.backend.library.dto.LibraryDetailResponse;
import com.mercury.backend.library.dto.LibrarySearchCondition;
import com.mercury.backend.library.dto.LibrarySummaryResponse;
import com.mercury.backend.library.dto.VisitableCondition;
import com.mercury.backend.library.dto.VisitableLibrariesResponse;
import com.mercury.backend.library.service.LibraryQueryService;
import com.mercury.backend.member.service.FavoriteService;

import lombok.RequiredArgsConstructor;

import java.util.List;
import com.mercury.backend.library.dto.LibraryMarkerResponse;

/* 도서관 API (누구나) */
@RestController
@RequiredArgsConstructor
public class LibraryController {

    private static final int UPCOMING_LIMIT = 3;     // 6.3: 도서관 상세에 보이는 예정 행사 수 (API 목록 LIB-03)

    private final LibraryQueryService libraryQueryService;
    private final FavoriteService favoriteService;      // 5.7: 상세의 favorite 값
    private final EventQueryService eventQueryService;  // 6.3: 상세의 예정 행사

    /* API-LIB-01 GET /api/libraries?keyword=&district=&days=&from=&to=&quick=&type=&lat=&lng=&radiusKm=&sort=&page=&size= */
    @GetMapping("/api/libraries")
    public ApiResponse<PageResponse<LibrarySummaryResponse>> searchLibraries(
            @ModelAttribute LibrarySearchCondition condition) {
        return ApiResponse.ok(libraryQueryService.searchLibraries(condition));
    }

    /* API-LIB-02 GET /api/libraries/markers (요청 값은 LIB-01과 같고 page·size만 안 씀) */
    @GetMapping("/api/libraries/markers")
    public ApiResponse<List<LibraryMarkerResponse>> getMarkers(@ModelAttribute LibrarySearchCondition condition) {
        return ApiResponse.ok(libraryQueryService.getMarkers(condition));
    }

    /*
     * [7.1] API-LIB-04 GET /api/libraries/visitable?days=WEEKDAY,SAT&slots=EVENING&lat=37.57&lng=126.98
     *       (위치가 없으면 &districts=0011,0012) 갈 수 있는 도서관. 누구나 (AI 추천과 따로, 화면이 동시에 불러요)
     * 주의: /api/libraries/{id} 와 모양이 비슷하지만 스프링은 글자가 딱 맞는 visitable을 먼저 골라요
     */
    @GetMapping("/api/libraries/visitable")
    public ApiResponse<VisitableLibrariesResponse> getVisitable(@ModelAttribute VisitableCondition condition) {
        return ApiResponse.ok(libraryQueryService.getVisitable(condition));
    }

    /*
     * API-LIB-03 GET /api/libraries/{id} 도서관 상세
     * 누구나 볼 수 있음. 로그인했으면 memberId가 들어와서 favorite(즐겨찾기 별)을 채움, 비로그인이면 null → false
     */
    @GetMapping("/api/libraries/{id}")
    public ApiResponse<LibraryDetailResponse> getLibrary(@PathVariable Long id,
            @AuthenticationPrincipal Long memberId) {
        boolean favorite = favoriteService.isFavorite(memberId, id);
        LibraryDetailResponse detail = libraryQueryService.getLibrary(id, favorite);   // 없거나 숨김이면 여기서 404

        // [6.3] 예정 행사 앞 3개 + 전체 수 (S3 상세. 전체 수 > 3이면 화면이 [더보기] → /api/events?libraryId=)
        List<EventItemResponse> all = eventQueryService.getUpcomingAtLibrary(id);
        List<LibraryDetailResponse.UpcomingEvent> events = all.stream()
                .limit(UPCOMING_LIMIT)
                .map(e -> new LibraryDetailResponse.UpcomingEvent(e.id(), e.title(), e.startDate(), e.endDate(),
                        e.timeText()))
                .toList();
        return ApiResponse.ok(detail.withUpcomingEvents(events, all.size()));
    }
}