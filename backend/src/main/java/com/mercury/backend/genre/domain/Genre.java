package com.mercury.backend.genre.domain;

import java.time.LocalDateTime;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/*
 * [7.1] genre: 추천 마법사 1/5 주제(장르) (ERD v9 4-2)
 * 처음 목록은 seed 06_genre.sql. 추가·이름·순서 바꾸기는 관리자 화면(ADM-06, 12월)에서
 * 7.1에서는 읽기만 해요 → 값을 바꾸는 메서드가 없어요
 * [8.3] ADM-14 추가(create)·고치기(edit)를 더함. 지우기는 없어요 (API v2 ADM-14가 GET·POST·PATCH만)
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Genre {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;                 // DB가 INT라서 Integer (ForbiddenWord와 같음)

    private String name;                // "소설" (UQ)

    private int sortOrder;              // 마법사 버튼 순서

    private LocalDateTime updatedAt;

    private Long updatedBy;             // 고친 관리자 번호 (seed로 넣은 건 null). Library.updatedBy와 같은 방식

    /* [8.3] ADM-14 추가 */
    public static Genre create(String name, int sortOrder, Long adminId, LocalDateTime now) {
        Genre g = new Genre();
        g.name = name;
        g.sortOrder = sortOrder;
        g.updatedBy = adminId;
        g.updatedAt = now;
        return g;
    }

    /*
     * [8.3] ADM-14 고치기: null = 안 보냄 = 그대로
     * KDC 앞자리만 바꿔도 이걸 불러서 "누가 언제 이 장르를 고쳤나"(updated_by·updated_at)는 남겨요
     */
    public void edit(String name, Integer sortOrder, Long adminId, LocalDateTime now) {
        if (name != null) {
            this.name = name;
        }
        if (sortOrder != null) {
            this.sortOrder = sortOrder;
        }
        this.updatedBy = adminId;
        this.updatedAt = now;
    }
}
