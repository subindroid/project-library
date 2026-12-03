package com.mercury.backend.notification.domain;

import com.mercury.backend.global.common.BaseTimeEntity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/*
 * [8.3] notice: 공지 (ERD v9 4-16 아래 notice 표, ADM-06 ③)
 * - 누구나 보는 목록·상세(COMMON-05)는 visible = TRUE만. 관리자(ADM-15)는 숨긴 것도 봐요
 * - 작성·수정한 관리자는 회원 번호(Long)로만 둬요 (NotificationLog.sentBy, Genre.updatedBy와 같은 방식)
 * - created_at·updated_at은 부모(BaseTimeEntity)가 채움. updated_at은 칸이 실제로 바뀔 때만 바뀜
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)   // JPA가 쓰는 빈 생성자. 밖에서는 create()로만 만들게
public class Notice extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;                 // BIGINT → Long

    private String title;            // 100자 이하
    private String content;          // TEXT. 줄바꿈(\n) 그대로 저장 → 화면이 whitespace-pre-line으로 보여 줌
    private boolean visible;         // 보이기. DB 칸 이름 visible (is 안 붙임, 작업지침)
    private Long createdBy;          // 쓴 관리자 (NOT NULL)
    private Long updatedBy;          // 마지막으로 고친 관리자 (처음엔 null)

    /* ADM-15 작성 */
    public static Notice create(String title, String content, boolean visible, Long adminId) {
        Notice n = new Notice();
        n.title = title;
        n.content = content;
        n.visible = visible;
        n.createdBy = adminId;
        return n;
    }

    /*
     * ADM-15 수정: null인 칸은 "안 보냄" → 그대로 둠
     * 세 칸 모두 DB에서 NOT NULL이라 "null로 비우기"가 없어서 JsonNode까지는 필요 없어요 (8.2 행사 보정과 다른 점)
     */
    public void edit(String title, String content, Boolean visible, Long adminId) {
        if (title != null) {
            this.title = title;
        }
        if (content != null) {
            this.content = content;
        }
        if (visible != null) {
            this.visible = visible;
        }
        this.updatedBy = adminId;
    }
}
