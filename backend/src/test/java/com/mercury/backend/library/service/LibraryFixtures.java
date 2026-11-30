package com.mercury.backend.library.service;

import java.math.BigDecimal;

import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

import com.mercury.backend.library.domain.District;
import com.mercury.backend.library.domain.Library;
import com.mercury.backend.library.domain.LibrarySource;
import com.mercury.backend.library.domain.LibraryType;

/*
 * [8.2] 관리자 API 테스트들이 같이 쓰는 가짜 도서관·구 만들기
 * 엔티티 생성자가 protected라서 BeanUtils.instantiateClass로 만들고, 칸은 ReflectionTestUtils로 채워요
 * (테스트 전용. 실제 코드는 이렇게 만들지 않아요)
 */
public final class LibraryFixtures {

    private LibraryFixtures() {
    }

    public static District district(String code, String name) {
        District d = BeanUtils.instantiateClass(District.class);
        ReflectionTestUtils.setField(d, "code", code);
        ReflectionTestUtils.setField(d, "name", name);
        return d;
    }

    /* 서울 출처 공공도서관 하나 (마포구, 좌표 있음) */
    public static Library library(Long id, String name) {
        Library l = BeanUtils.instantiateClass(Library.class);
        ReflectionTestUtils.setField(l, "id", id);
        ReflectionTestUtils.setField(l, "source", LibrarySource.SEOUL);
        ReflectionTestUtils.setField(l, "name", name);
        ReflectionTestUtils.setField(l, "libraryType", LibraryType.PUBLIC);
        ReflectionTestUtils.setField(l, "district", district("0011", "마포구"));
        ReflectionTestUtils.setField(l, "address", "서울특별시 마포구 성미산로 128");
        ReflectionTestUtils.setField(l, "phone", "02-111-2222");
        ReflectionTestUtils.setField(l, "lat", new BigDecimal("37.5635"));
        ReflectionTestUtils.setField(l, "lng", new BigDecimal("126.9084"));
        return l;
    }
}
