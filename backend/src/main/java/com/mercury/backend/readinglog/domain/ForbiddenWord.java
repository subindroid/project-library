package com.mercury.backend.readinglog.domain;

import java.time.LocalDateTime;

import org.hibernate.annotations.CreationTimestamp;

import com.mercury.backend.member.domain.Member;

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
 * forbidden_word: 금칙어 (ERD v9, ADM-06 필수)
 * - 닉네임(5.5)과 리뷰(BOOK-05)가 같이 씀. 그래서 리뷰가 있는 readinglog 패키지 (패키지 개편안 1104)
 * - updated_at이 없어서 BaseTimeEntity를 안 씀 (created_at만)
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

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private Member createdBy;           // 넣은 관리자 (처음 seed로 넣은 건 null)
}