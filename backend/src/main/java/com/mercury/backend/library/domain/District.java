package com.mercury.backend.library.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/* district: 서울 25개 구 (ERD v8 4-4). 초기 데이터로만 넣어요. */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class District {

    @Id
    private String code;          // "0008" (앞자리 0 때문에 문자열)

    private String name;          // "강남구"

    private String searchUrl;     // 구 통합도서관 검색 주소, 없으면 null

    private int sortOrder;        // 드롭다운 순서
}
