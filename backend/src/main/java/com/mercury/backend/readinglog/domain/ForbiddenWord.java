package com.mercury.backend.readinglog.domain;

import java.time.LocalDateTime;

import org.hibernate.annotations.CreationTimestamp;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/*
 * forbidden_word: 금칙어 (ERD v9, ADM-06 필수)
 * - 닉네임(5.5)과 리뷰(BOOK-05)가 같이 씀. 그래서 리뷰가 있는 readinglog 패키지 (패키지 개편안 1104)
 * - updated_at이 없어서 BaseTimeEntity를 안 씀 (created_at만)
 * - [8.3] created_by를 Member 엔티티 대신 회원 번호(Long)로 바꿈 (Genre.updatedBy, Notice.createdBy와 같은 방식)
 *     이유: 관리자가 추가할 때 Member를 얻으려면 readinglog → member 패키지를 불러야 하는데,
 *           member(NicknameService)가 이미 readinglog(ForbiddenWordChecker)를 불러서 화살표가 양쪽이 돼 버림
 *     DB 칸·FK는 그대로라 schema.sql은 안 바뀜 (getCreatedBy()를 쓰던 곳도 없었음)
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ForbiddenWord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;                 // DB가 INT라서 Long이 아니라 Integer

    private String word;

    @CreationTimestamp
    private LocalDateTime createdAt;

    private Long createdBy;             // 넣은 관리자 번호 (처음 seed로 넣은 건 null)

    /* [8.3] ADM-21 관리자가 추가 (word는 서비스가 정리해서 줌) */
    public static ForbiddenWord create(String word, Long adminId) {
        ForbiddenWord w = new ForbiddenWord();
        w.word = word;
        w.createdBy = adminId;
        return w;
    }
}
