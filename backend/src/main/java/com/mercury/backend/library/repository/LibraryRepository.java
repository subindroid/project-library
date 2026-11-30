package com.mercury.backend.library.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mercury.backend.library.domain.Library;
import com.mercury.backend.library.domain.LibraryStatus;
import com.mercury.backend.library.domain.LibraryType;

public interface LibraryRepository extends JpaRepository<Library, Long> {

    // 숨김(active = FALSE)이 아닌 도서관 하나. 구(district)도 같이 가져옴(@EntityGraph) → 구 이름 꺼낼 때 쿼리가 또 안 나감
    @EntityGraph(attributePaths = "district")
    Optional<Library> findByIdAndActiveTrue(Long id);

    // 숨김이 아닌 도서관 전부 + 구 (목록·마커 조건 검사용, 약 1,338곳)
    @EntityGraph(attributePaths = "district")
    List<Library> findAllByActiveTrue();

    // [6.5] 이 번호들 중 숨김이 아닌 도서관 + 구 (소장 도서관 목록)
    @EntityGraph(attributePaths = "district")
    List<Library> findAllByIdInAndActiveTrue(Collection<Long> ids);

    // [8.2] 관리자 상세(API-ADM-06): 숨긴 도서관도 열려야 해서 active 조건 없음 + 구 같이
    @EntityGraph(attributePaths = "district")
    Optional<Library> findWithDistrictById(Long id);

    /*
     * [8.2] 관리자 도서관 목록 (API-ADM-05): 숨긴 도서관도 나옴. 조건이 null이면 그 조건은 안 씀
     *  keyword  = 이름 또는 주소 일부 (LIB-01과 같은 규칙, #35)
     *  parseFail = true면 "운영시간 해석 실패 + 운영 중" 만 (수집 R7이 세는 것과 같은 기준, 휴관중은 안 셈)
     * 번호 순. 페이지는 Pageable로 (count 쿼리는 Spring이 알아서 만듦)
     */
    @EntityGraph(attributePaths = "district")
    @Query("""
            select l from Library l
            where (:keyword is null
                   or l.name like concat('%', :keyword, '%')
                   or l.address like concat('%', :keyword, '%'))
              and (:districtCode is null or l.district.code = :districtCode)
              and (:type is null or l.libraryType = :type)
              and (:active is null or l.active = :active)
              and (:parseFail = false
                   or (l.hoursParseOk = false and l.status = com.mercury.backend.library.domain.LibraryStatus.OPEN))
            order by l.id
            """)
    Page<Library> adminSearch(@Param("keyword") String keyword, @Param("districtCode") String districtCode,
            @Param("type") LibraryType type, @Param("active") Boolean active, @Param("parseFail") boolean parseFail,
            Pageable pageable);

    // [8.2] 대시보드 "파싱 실패" 수: 보이는 + 운영 중 + 운영시간 해석 실패 (목록 ?parseFail=true&active=true 와 같은 기준)
    long countByActiveTrueAndHoursParseOkFalseAndStatus(LibraryStatus status);
}
