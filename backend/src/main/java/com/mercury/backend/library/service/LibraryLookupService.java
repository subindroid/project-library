package com.mercury.backend.library.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.library.domain.Library;
import com.mercury.backend.library.repository.LibraryRepository;

import lombok.RequiredArgsConstructor;

/*
 * [6.1] 다른 패키지(event)가 도서관 엔티티를 받아 갈 때 쓰는 창구
 * 패키지 규칙: event는 LibraryRepository를 직접 못 써요 → 이 서비스를 거쳐요
 * (LibraryQueryService는 5.7 즐겨찾기도 고치는 파일이라, 겹치지 않게 새 파일로 뺐어요)
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LibraryLookupService {

    private final LibraryRepository libraryRepository;

    /* 보이는(active) 도서관 전부. 행사 ↔ 도서관 연결(E6)에 써요. 약 1,338곳이라 한 번에 읽어도 괜찮아요 */
    public List<Library> findActiveLibraries() {
        return libraryRepository.findAllByActiveTrue();
    }
}