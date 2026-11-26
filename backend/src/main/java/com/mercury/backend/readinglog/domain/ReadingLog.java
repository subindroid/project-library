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
 * [6.6] 읽었어요(LOG-02)·고치기(LOG-03)에 쓰는 메서드 3개를 더했어요 (create, changeRating, changeReview)
 *       값 검사(별점 1~5, 리뷰 300자, 금칙어)는 서비스가 먼저 끝내고 여기에는 "검사를 통과한 값"만 들어와요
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

    /*
     * [6.6] 새 기록 (LOG-02 읽었어요)
     * member: 회원 "번호표" 객체(EntityManager.getReference)여도 돼요. INSERT에는 번호(member_id)만 쓰니까
     * createdAt = updatedAt = 지금. 읽은 날짜는 createdAt의 날짜로 보여 줘요 (ERD v6 read_date 삭제)
     */
    public static ReadingLog create(Member member, String isbn13, int rating, String review, LocalDateTime now) {
        ReadingLog log = new ReadingLog();
        log.member = member;
        log.isbn13 = isbn13;
        log.rating = rating;
        log.review = review;
        log.createdAt = now;
        log.updatedAt = now;
        return log;
    }

    /* [6.6] 별점 바꾸기 (LOG-03). createdAt(읽은 날짜)은 그대로 */
    public void changeRating(int rating, LocalDateTime now) {
        this.rating = rating;
        this.updatedAt = now;
    }

    /* [6.6] 리뷰 글 바꾸기 (LOG-03). null이면 리뷰 글만 지움 (별점·서재는 그대로) */
    public void changeReview(String review, LocalDateTime now) {
        this.review = review;
        this.updatedAt = now;
    }
}