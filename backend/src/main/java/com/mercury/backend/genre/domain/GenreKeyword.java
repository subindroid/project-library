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
 * [7.1] genre_keyword: 주제별 마법사 2/5 키워드 칩 (ERD v9 4-3, AI-04 ③)
 * 칩 글자는 AI 프롬프트에 그대로 들어가요(AI-05 ②) → 사용자가 직접 쓴 글이 아니라 관리자가 정한 글자만 들어가는 셈
 * 장르를 엔티티(@ManyToOne)로 잇지 않고 번호(genreId)로만 둬요 [제안]
 *   → 칩 목록은 "장르 번호로 묶기"만 하면 돼서, 장르 이름은 GenreService가 장르 표에서 따로 붙여요
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GenreKeyword {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    private Integer genreId;            // genre_id 칸 (스프링이 genreId → genre_id로 이름을 바꿔 찾아요)

    private String keyword;             // "우주" (30자 이하)

    private int sortOrder;              // 칩 순서

    private LocalDateTime updatedAt;

    private Long updatedBy;
}