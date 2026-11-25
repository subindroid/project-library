package com.mercury.backend.library.service;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.library.domain.ExternalSource;
import com.mercury.backend.library.domain.Library;
import com.mercury.backend.library.domain.LibraryCodeLink;
import com.mercury.backend.library.domain.LinkStatus;
import com.mercury.backend.library.repository.LibraryCodeLinkRepository;
import com.mercury.backend.library.repository.LibraryRepository;

import lombok.RequiredArgsConstructor;

/*
 * [6.1] 다른 패키지(event)가 도서관 엔티티를 받아 갈 때 쓰는 창구
 * [6.5] book(소장 조회)도 여기로: 외부 코드 → 도서관 번호, 번호 → 도서관
 * 패키지 규칙: event는 LibraryRepository를 직접 못 써요 → 이 서비스를 거쳐요
 * (LibraryQueryService는 5.7 즐겨찾기도 고치는 파일이라, 겹치지 않게 새 파일로 뺐어요)
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LibraryLookupService {

    private final LibraryRepository libraryRepository;
    private final LibraryCodeLinkRepository libraryCodeLinkRepository;     // [6.5]

    /* 보이는(active) 도서관 전부. 행사 ↔ 도서관 연결(E6)에 써요. 약 1,338곳이라 한 번에 읽어도 괜찮아요 */
    public List<Library> findActiveLibraries() {
        return libraryRepository.findAllByActiveTrue();
    }

    /*
     * [6.5] 외부 코드 → 우리 도서관 번호 (CONFIRMED만, 규칙 C3)
     * 예) D4L: "111453" → 37,  NLK: "NLK" → 1337. 연결표에 없는 코드는 맵에 없음 → 소장 결과에서 버려요
     */
    public Map<String, Long> confirmedLibraryIds(ExternalSource source) {
        Map<String, Long> ids = new HashMap<>();
        for (LibraryCodeLink link : libraryCodeLinkRepository.findAllBySourceAndStatus(source, LinkStatus.CONFIRMED)) {
            if (link.getLibrary() != null) {          // CONFIRMED인데 도서관이 비면 안 되지만(ERD 5장) 혹시 몰라서
                ids.put(link.getSourceCode(), link.getLibrary().getId());
            }
        }
        return ids;
    }

    /* [6.5] 번호들 중 보이는(active) 도서관 + 구 */
    public List<Library> findActiveByIds(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return libraryRepository.findAllByIdInAndActiveTrue(ids);
    }
}
