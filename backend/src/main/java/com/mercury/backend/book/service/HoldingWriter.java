package com.mercury.backend.book.service;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.book.domain.HoldingFetch;
import com.mercury.backend.book.domain.HoldingLibrary;
import com.mercury.backend.book.domain.HoldingSource;
import com.mercury.backend.book.repository.HoldingFetchRepository;
import com.mercury.backend.book.repository.HoldingLibraryRepository;

import lombok.RequiredArgsConstructor;

/*
 * [6.5] 소장 조회 결과 저장 (짧은 트랜잭션, BookWriter와 같은 이유로 따로)
 * 성공한 결과만 저장해요. 8초 넘음·오류는 저장 안 함 (규칙 C4: "없음"으로 하루 동안 잘못 보이지 않게)
 */
@Service
@RequiredArgsConstructor
@Transactional
public class HoldingWriter {

    private final HoldingFetchRepository fetchRepository;
    private final HoldingLibraryRepository libraryRepository;

    /* (ISBN, 출처) 결과를 새것으로 바꿈: 예전 줄 지우기 → 새 줄 → 도서관들 */
    public void replace(String isbn13, HoldingSource source, Collection<Long> libraryIds, LocalDateTime now) {
        fetchRepository.deleteOne(isbn13, source);
        HoldingFetch fetch = fetchRepository.save(HoldingFetch.of(isbn13, source, now));
        List<HoldingLibrary> rows = libraryIds.stream().distinct()
                .map(id -> HoldingLibrary.of(fetch.getId(), id))
                .toList();
        libraryRepository.saveAll(rows);
    }

    /* 7일 지난 조회 지우기 (규칙 C9) */
    public int deleteOlderThan(LocalDateTime before) {
        return fetchRepository.deleteOlderThan(before);
    }
}
