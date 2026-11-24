package com.mercury.backend.event.dto;

import com.mercury.backend.event.domain.EventKind;
import com.mercury.backend.event.domain.EventStatus;
import com.mercury.backend.event.domain.FeeFilter;
import com.mercury.backend.event.domain.TargetGroup;

/*
 * [6.3] API-EVT-01 요청 값 (?kind=EVENT&status=ONGOING&target=CHILD&fee=FREE&libraryId=12&page=0&size=20)
 * 안 보낸 값은 null → 서비스가 기본값(EVENT, ONGOING, 전체, 0, 20)으로
 * enum에 없는 값(kind=ABC)은 스프링이 바꾸다 실패 → GlobalExceptionHandler가 400 INVALID_INPUT
 */
public record EventSearchCondition(
        EventKind kind,
        EventStatus status,
        TargetGroup target,     // CHILD / ADULT만 뜻이 있음. BOTH를 보내면 전체와 같음
        FeeFilter fee,
        Long libraryId,
        Integer page,
        Integer size) {
}