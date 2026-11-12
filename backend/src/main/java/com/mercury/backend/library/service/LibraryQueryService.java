package com.mercury.backend.library.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.library.domain.ExternalSource;
import com.mercury.backend.library.domain.Library;
import com.mercury.backend.library.domain.LibraryHours;
import com.mercury.backend.library.domain.LinkStatus;
import com.mercury.backend.library.dto.LibraryDetailResponse;
import com.mercury.backend.library.repository.HolidayRepository;
import com.mercury.backend.library.repository.LibraryCodeLinkRepository;
import com.mercury.backend.library.repository.LibraryHoursRepository;
import com.mercury.backend.library.repository.LibraryRepository;

import lombok.RequiredArgsConstructor;

/* 도서관 조회 (읽기 전용). 목록·마커(LIB-01·02)는 PR ②에서 여기에 추가 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LibraryQueryService {

    private final LibraryRepository libraryRepository;
    private final LibraryHoursRepository libraryHoursRepository;
    private final LibraryCodeLinkRepository libraryCodeLinkRepository;
    private final HolidayRepository holidayRepository;
    private final OpenNowCalculator openNowCalculator;
    private final Clock clock;                       // TimeConfig가 넣어 주는 서울 시계

    /* API-LIB-03 도서관 상세. 없거나 숨김이면 404 LIBRARY_NOT_FOUND */
    public LibraryDetailResponse getLibrary(Long id) {
        Library library = libraryRepository.findByIdAndActiveTrue(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.LIBRARY_NOT_FOUND));

        List<LibraryHours> hours = libraryHoursRepository.findByLibraryIdOrderByWeekdayAscPeriodAsc(id);

        LocalDateTime now = LocalDateTime.now(clock);
        boolean isHoliday = holidayRepository.existsById(now.toLocalDate());   // 오늘이 공휴일인가
        Boolean openNow = openNowCalculator.isOpen(library, hours, now, isHoliday);

        boolean holdingsAvailable = libraryCodeLinkRepository.existsByLibraryIdAndSourceInAndStatus(
                id, List.of(ExternalSource.D4L, ExternalSource.NLK), LinkStatus.CONFIRMED);

        return LibraryDetailResponse.of(library, hours, openNow, holdingsAvailable);
    }
}