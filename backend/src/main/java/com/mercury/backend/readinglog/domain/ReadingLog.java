package com.mercury.backend.readinglog.domain;

import java.time.LocalDateTime;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.mercury.backend.member.domain.Member;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/*
 * reading_log: 내 서재·별점·리뷰 (ERD v9 4-12)
 * [6.5] 책 상세(BOOK-03)의 평균 별점·리뷰 수·내 기록·최신 리뷰를 읽으려고 먼저 만들어요 (읽기만)
 *       읽었어요·고치기·지우기(LOG-01~04)는 6.6에서 이 파일에 메서드를 더해요
 * - 회원은 엔티티로 연결(@ManyToOne): 리뷰에 닉네임·프로필을 같이 보여 줘야 해서
 * - 책은 ISBN 글자로만 (book 엔티티를 안 읽어도 돼서)
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReadingLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id")
    private Member member;              // 탈퇴해도 줄은 남음 (member.withdrawn = true)

    @Column(columnDefinition = "CHAR(13)")
    private String isbn13;

    @JdbcTypeCode(SqlTypes.TINYINT)
    private int rating;                 // 1~5

    private String review;              // 리뷰 글. 별점만 남겼으면 null

    private LocalDateTime createdAt;    // 읽었어요 누른 시각 (읽은 날짜로 보여 줌)

    private LocalDateTime updatedAt;

    private LocalDateTime reviewRemindedAt;
}
