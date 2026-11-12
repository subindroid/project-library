package com.mercury.backend.library.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mercury.backend.library.domain.District;

public interface DistrictRepository extends JpaRepository<District, String> {

    // 메서드 이름만으로 쿼리를 만들어 줌: SELECT * FROM district ORDER BY sort_order
    List<District> findAllByOrderBySortOrderAsc();
}