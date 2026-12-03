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
 * [8.3] ADM-22 추가(create)·고치기(edit)를 더함 (지우기는 저장소 delete)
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

    /* [8.3] ADM-22 추가 */
    public static GenreKeyword create(Integer genreId, String keyword, int sortOrder, Long adminId, LocalDateTime now) {
        GenreKeyword k = new GenreKeyword();
        k.genreId = genreId;
        k.keyword = keyword;
        k.sortOrder = sortOrder;
        k.updatedBy = adminId;
        k.updatedAt = now;
        return k;
    }

    /* [8.3] ADM-22 고치기: null = 그대로. 다른 장르로 옮기기는 없음 (지우고 그 장르에 새로 넣기) */
    public void edit(String keyword, Integer sortOrder, Long adminId, LocalDateTime now) {
        if (keyword != null) {
            this.keyword = keyword;
        }
        if (sortOrder != null) {
            this.sortOrder = sortOrder;
        }
        this.updatedBy = adminId;
        this.updatedAt = now;
    }
}
