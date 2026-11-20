package com.mercury.backend.library.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.library.domain.Holiday;
import com.mercury.backend.library.repository.HolidayRepository;

import lombok.RequiredArgsConstructor;

/*
 * [6.4] 공휴일 반영 (규칙 6-5 H5). holiday 표는 library 패키지가 맡아서 여기 둬요
 * 넘겨받은 해마다: 그 해 줄을 지우고 다시 넣기. 한 트랜잭션이라 중간에 실패하면 전부 그대로
 * 넘기지 않은 해(0건이라 건너뛴 내년 등)는 안 건드려요 (H6)
 */
@Service
@RequiredArgsConstructor
public class HolidaySyncService {

    private final HolidayRepository holidayRepository;

    /* 해 → 그 해 공휴일(날짜 → 이름). 돌려주는 값: 넣은 줄 수 */
    @Transactional
    public int replaceYears(Map<Integer, Map<LocalDate, String>> byYear, LocalDateTime now) {
        int saved = 0;
        for (Map.Entry<Integer, Map<LocalDate, String>> e : byYear.entrySet()) {
            int year = e.getKey();
            holidayRepository.deleteBetween(LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31));
            List<Holiday> rows = e.getValue().entrySet().stream()
                    .map(d -> Holiday.of(d.getKey(), d.getValue(), now))
                    .toList();
            holidayRepository.saveAll(rows);
            saved += rows.size();
        }
        return saved;
    }
}