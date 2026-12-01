package com.mercury.backend.member.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mercury.backend.member.domain.FavoriteLibrary;
import com.mercury.backend.member.dto.FavoriteMember;

public interface FavoriteLibraryRepository extends JpaRepository<FavoriteLibrary, Long> {

    // 이 회원이 이 도서관을 즐겨찾기했나 (LIB-03 favorite, FAV-02 "이미 있으면 그대로")
    boolean existsByMemberIdAndLibraryId(Long memberId, Long libraryId);

    // 내 즐겨찾기 전부, 최근 것부터. 도서관 + 구까지 한 번에 읽음(@EntityGraph) → 줄마다 쿼리가 또 안 나감
    @EntityGraph(attributePaths = {"library", "library.district"})
    List<FavoriteLibrary> findByMemberIdOrderByCreatedAtDescIdDesc(Long memberId);

    // [6.5] 내가 즐겨찾기한 도서관 번호들 (소장 도서관 목록의 favorite)
    @Query("select f.library.id from FavoriteLibrary f where f.memberId = :memberId")
    List<Long> findLibraryIdsByMemberId(@Param("memberId") Long memberId);

    // 해제. 지운 줄 수를 돌려줌(없으면 0). @Modifying = 고치는 쿼리라는 표시
    @Modifying
    @Query("delete from FavoriteLibrary f where f.memberId = :memberId and f.library.id = :libraryId")
    int deleteByMemberAndLibrary(@Param("memberId") Long memberId, @Param("libraryId") Long libraryId);

    // [6.7] 탈퇴: 이 회원의 즐겨찾기 전부 지우기. 지운 줄 수를 돌려줌
    @Modifying
    @Query("delete from FavoriteLibrary f where f.memberId = :memberId")
    int deleteAllByMemberId(@Param("memberId") Long memberId);

    /*
     * [7.5] NOTI-01: 이 도서관들을 즐겨찾기한 회원 (도서관 번호, 회원 번호) 쌍
     * select new ... = 결과 한 줄을 바로 FavoriteMember 레코드로 만들어 줌 (Object[]보다 읽기 쉬움)
     */
    @Query("select new com.mercury.backend.member.dto.FavoriteMember(f.library.id, f.memberId) "
            + "from FavoriteLibrary f where f.library.id in :libraryIds")
    List<FavoriteMember> findMembersOfLibraries(@Param("libraryIds") Collection<Long> libraryIds);
}
