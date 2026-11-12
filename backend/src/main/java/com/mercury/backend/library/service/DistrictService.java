package com.mercury.backend.library.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.library.dto.DistrictResponse;
import com.mercury.backend.library.repository.DistrictRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor                 // final 칸을 받는 생성자를 롬복이 만들어 줌 → 스프링이 저장소를 넣어 줌
@Transactional(readOnly = true)          // 읽기만 하는 서비스
public class DistrictService {

    private final DistrictRepository districtRepository;

    /* 구 25개를 드롭다운 순서(sort_order)대로 */
    public List<DistrictResponse> getDistricts() {
        return districtRepository.findAllByOrderBySortOrderAsc().stream()
                .map(DistrictResponse::from)    // 엔티티 → 응답 모양
                .toList();
    }
}