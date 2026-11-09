package com.mercury.backend.global.common;

import java.time.LocalDateTime;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;

/*
 * created_at / updated_at 두 칸을 가진 테이블이 같이 쓰는 부모 클래스 (패키지 개편안 1장 global/common)
 * - created_at: 처음 저장할 때 한 번 채움
 * - updated_at: 칸이 실제로 바뀌어 UPDATE될 때만 바뀜 (데이터 점검 규칙 1-1 "updated_at은 바뀐 때만")
 * @MappedSuperclass = 이 클래스 자체는 테이블이 아니고, 칸만 물려줌
 */
@Getter
@MappedSuperclass
public abstract class BaseTimeEntity {

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;
}
