package com.mercury.backend.event.dto;

import com.mercury.backend.event.domain.EventValues;

/*
 * [6.1] 점검을 통과한 행사 한 건 (아직 DB 저장 전)
 * sourceKey = cultcode 숫자 (E7), values = 수집이 덮어쓰는 칸들
 */
public record CollectedEvent(String sourceKey, EventValues values) {
}