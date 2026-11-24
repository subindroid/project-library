package com.mercury.backend.library.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import com.mercury.backend.event.service.EventQueryService;
import com.mercury.backend.global.common.ApiResponse;
import com.mercury.backend.global.common.PageResponse;
import com.mercury.backend.library.dto.LibraryDetailResponse;
import com.mercury.backend.library.dto.LibrarySearchCondition;
import com.mercury.backend.library.dto.LibrarySummaryResponse;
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
     * API-LIB-03 GET /api/libraries/{id} 도서관 상세
     * 누구나 볼 수 있음. 로그인했으면 memberId가 들어와서 favorite(즐겨찾기 별)을 채움, 비로그인이면 null → false
     */
    @GetMapping("/api/libraries/{id}")
    public ApiResponse<LibraryDetailResponse> getLibrary(@PathVariable Long id,
            @AuthenticationPrincipal Long memberId) {
        boolean favorite = favoriteService.isFavorite(memberId, id);
        LibraryDetailResponse detail = libraryQueryService.getLibrary(id, favorite);   // 없거나 숨김이면 여기서 404

        // [6.3] 예정 행사 3개 (S3 상세. [더보기]는 화면이 /api/events?libraryId=로)
        List<LibraryDetailResponse.UpcomingEvent> events = eventQueryService.getUpcomingAtLibrary(id, UPCOMING_LIMIT)
                .stream()
                .map(e -> new LibraryDetailResponse.UpcomingEvent(e.id(), e.title(), e.startDate(), e.endDate(),
                        e.timeText()))
                .toList();
        return ApiResponse.ok(detail.withUpcomingEvents(events));
    }
}