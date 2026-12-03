package com.mercury.backend.genre.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/*
 * [8.3] genre_kdc: 장르 ↔ KDC 앞자리 (ERD v9 4-2, ADM-06 ①)
 * 예) 소설 ↔ "813"(한국 소설), "823"(영미 소설) / 과학 ↔ "4"(자연과학 전체)
 * 한 장르에 여러 줄. 같은 장르에 같은 앞자리 두 번은 DB UQ(genre_id, kdc_prefix)가 막음
 * 글자로 둬요("4"와 "40"은 다른 뜻, 숫자로 두면 "040"의 0이 사라져서). DB CHECK: 숫자 1~3자리
 * GenreKeyword처럼 장르를 번호(genreId)로만 이어요
 *
 * [확정: 코드] 지금 이 표를 읽는 기능은 없어요 (AI 추천은 AI가 책을 직접 고름, 10/26 결정).
 *   관리자가 정해 두는 값 → 나중에 "장르로 인기 도서 거르기" 같은 기능이 생기면 씀
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GenreKdc {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    private Integer genreId;

    private String kdcPrefix;           // "813" (kdc_prefix 칸)

    public static GenreKdc create(Integer genreId, String kdcPrefix) {
        GenreKdc k = new GenreKdc();
        k.genreId = genreId;
        k.kdcPrefix = kdcPrefix;
        return k;
    }
}
