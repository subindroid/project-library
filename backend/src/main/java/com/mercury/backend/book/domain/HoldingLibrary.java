package com.mercury.backend.book.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/*
 * [6.5] holding_library: 소장 조회 결과 도서관 한 곳 (ERD 4-15)
 * 번호만 들고 있어요(fetchId·libraryId). 도서관 이름 등은 응답 만들 때 library 패키지에 물어봐요
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class HoldingLibrary {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long fetchId;

    private Long libraryId;

    public static HoldingLibrary of(Long fetchId, Long libraryId) {
        HoldingLibrary h = new HoldingLibrary();
        h.fetchId = fetchId;
        h.libraryId = libraryId;
        return h;
    }
}
