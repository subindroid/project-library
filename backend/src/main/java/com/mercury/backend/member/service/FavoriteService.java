package com.mercury.backend.member.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.library.domain.Library;
import com.mercury.backend.library.dto.LibraryOpenInfo;
import com.mercury.backend.library.service.LibraryQueryService;
import com.mercury.backend.member.domain.FavoriteLibrary;
import com.mercury.backend.member.dto.FavoriteChangeResponse;
import com.mercury.backend.member.dto.FavoriteLibraryResponse;
import com.mercury.backend.member.dto.FavoriteMember;
import com.mercury.backend.member.repository.FavoriteLibraryRepository;

import lombok.RequiredArgsConstructor;

/*
 * 즐겨찾기 (API-FAV-01~03, MEM-03·04)
 * - 회원 번호는 요청에서 받지 않고 로그인 세션에서만 꺼냄 → 남의 즐겨찾기는 건드릴 방법이 없음 (API v2 "내 것은 /api/me")
 * - 도서관은 library 패키지의 LibraryQueryService로 찾음 (다른 패키지 repository는 직접 안 씀, 패키지 개편안 규칙)
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FavoriteService {

    private final FavoriteLibraryRepository favoriteLibraryRepository;
    private final LibraryQueryService libraryQueryService;
    private final Clock clock;

    /* API-FAV-01 내 즐겨찾기 목록 (최근 것부터, 숨김 도서관도 남김) */
    public List<FavoriteLibraryResponse> getFavorites(Long memberId) {
        requireLogin(memberId);
        List<FavoriteLibrary> favorites = favoriteLibraryRepository.findByMemberIdOrderByCreatedAtDescIdDesc(memberId);
        List<Library> libraries = favorites.stream().map(FavoriteLibrary::getLibrary).toList();
        Map<Long, LibraryOpenInfo> open = libraryQueryService.getOpenInfo(libraries);
        return favorites.stream()
                .map(f -> FavoriteLibraryResponse.of(f, open.get(f.getLibrary().getId())))
                .toList();
    }

    /* API-FAV-02 추가. 이미 있으면 그대로 200 (몇 번 눌러도 결과가 같음). 없는·숨김 도서관은 404 */
    @Transactional
    public FavoriteChangeResponse add(Long memberId, Long libraryId) {
        requireLogin(memberId);
        Library library = libraryQueryService.getActiveLibrary(libraryId);
        if (!favoriteLibraryRepository.existsByMemberIdAndLibraryId(memberId, libraryId)) {
            favoriteLibraryRepository.save(FavoriteLibrary.of(memberId, library, LocalDateTime.now(clock)));
        }
        return new FavoriteChangeResponse(libraryId, true);
    }

    /* API-FAV-03 해제. 원래 없어도 200 (몇 번 눌러도 결과가 같음). 숨김 도서관도 목록에서 뺄 수 있어야 해서 도서관은 안 찾음 */
    @Transactional
    public FavoriteChangeResponse remove(Long memberId, Long libraryId) {
        requireLogin(memberId);
        favoriteLibraryRepository.deleteByMemberAndLibrary(memberId, libraryId);
        return new FavoriteChangeResponse(libraryId, false);
    }

    /* LIB-03 상세의 favorite. 비로그인이면 false */
    public boolean isFavorite(Long memberId, Long libraryId) {
        return memberId != null && favoriteLibraryRepository.existsByMemberIdAndLibraryId(memberId, libraryId);
    }

    /* [6.5] 즐겨찾기한 도서관 번호들 (소장 도서관 목록 BOOK-05). 비로그인이면 빈 집합 */
    public Set<Long> favoriteLibraryIds(Long memberId) {
        if (memberId == null) {
            return Set.of();
        }
        return new HashSet<>(favoriteLibraryRepository.findLibraryIdsByMemberId(memberId));
    }

    /*
     * [7.5] NOTI-01: 이 도서관들을 즐겨찾기한 (도서관, 회원) 쌍 전부. 알림 쪽(EventPushService)이 불러요
     * 클래스에 붙은 readOnly 트랜잭션 그대로 (읽기만)
     */
    public List<FavoriteMember> findMembersOfLibraries(Collection<Long> libraryIds) {
        if (libraryIds.isEmpty()) {
            return List.of();
        }
        return favoriteLibraryRepository.findMembersOfLibraries(libraryIds);
    }

    /* SecurityConfig는 /api/me/** 를 막지 않아서(anyRequest permitAll) 여기서 401 */
    private static void requireLogin(Long memberId) {
        if (memberId == null) {
            throw new BusinessException(ErrorCode.LOGIN_REQUIRED);
        }
    }
}