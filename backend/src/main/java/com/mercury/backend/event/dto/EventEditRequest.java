package com.mercury.backend.event.dto;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import com.mercury.backend.event.domain.TargetGroup;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;

import tools.jackson.databind.JsonNode;

/*
 * [8.2] API-ADM-13 PATCH /api/admin/events/{id} 요청 (API v2 2-8)
 * { "libraryId": 12, "title": "…", "timeText": "…", "free": true, "targetGroup": "BOTH", "hidden": false }
 *
 * 왜 record에 바로 안 받나?
 *  이 API는 "안 보낸 칸 = 그대로" 와 "null을 보낸 칸 = 비우기"가 달라요
 *   - "targetGroup": null → 규칙으로 계산으로 되돌림,  "free": null → 다시 '확인 필요',  "libraryId": null → 연결 풀기
 *  record로 받으면 둘 다 null이 돼서 구별이 안 돼요 → JSON 그대로(JsonNode) 받아서 "키가 있나(has)"를 봐요
 *  sent = 보낸 키 이름들. 서비스는 sent.contains("free") 처럼 물어봐요
 */
public record EventEditRequest(
        Set<String> sent,
        Long libraryId,
        String title,
        String timeText,
        Boolean free,
        TargetGroup targetGroup,
        Boolean hidden) {

    public boolean has(String key) {
        return sent.contains(key);
    }

    /* JSON → 요청. 모양이 틀린 칸은 400 INVALID_INPUT {field} */
    public static EventEditRequest from(JsonNode body) {
        if (body == null || !body.isObject()) {
            throw invalid("body");
        }
        Set<String> sent = new HashSet<>();
        Long libraryId = null;
        String title = null;
        String timeText = null;
        Boolean free = null;
        TargetGroup targetGroup = null;
        Boolean hidden = null;

        if (body.has("libraryId")) {
            sent.add("libraryId");
            JsonNode v = body.get("libraryId");
            if (!v.isNull()) {
                if (!v.canConvertToLong() || !v.isIntegralNumber()) {
                    throw invalid("libraryId");
                }
                libraryId = v.asLong();
            }
        }
        if (body.has("title")) {
            sent.add("title");
            title = text(body.get("title"), "title", 300, false);   // 제목은 비울 수 없음
        }
        if (body.has("timeText")) {
            sent.add("timeText");
            timeText = text(body.get("timeText"), "timeText", 200, true);
        }
        if (body.has("free")) {
            sent.add("free");
            free = bool(body.get("free"), "free", true);
        }
        if (body.has("targetGroup")) {
            sent.add("targetGroup");
            JsonNode v = body.get("targetGroup");
            if (!v.isNull()) {
                try {
                    targetGroup = TargetGroup.valueOf(v.asString());
                } catch (IllegalArgumentException e) {
                    throw invalid("targetGroup");
                }
            }
        }
        if (body.has("hidden")) {
            sent.add("hidden");
            hidden = bool(body.get("hidden"), "hidden", false);
        }
        return new EventEditRequest(sent, libraryId, title, timeText, free, targetGroup, hidden);
    }

    /* 글자 칸: 글자여야 하고 max자 이하. nullable이면 null·빈 글자 → null */
    private static String text(JsonNode v, String field, int max, boolean nullable) {
        if (v.isNull()) {
            if (nullable) {
                return null;
            }
            throw invalid(field);
        }
        if (!v.isString()) {
            throw invalid(field);
        }
        String s = v.asString().strip();
        if (s.isEmpty()) {
            if (nullable) {
                return null;
            }
            throw invalid(field);
        }
        if (s.length() > max) {
            throw invalid(field);
        }
        return s;
    }

    private static Boolean bool(JsonNode v, String field, boolean nullable) {
        if (v.isNull() && nullable) {
            return null;
        }
        if (!v.isBoolean()) {
            throw invalid(field);
        }
        return v.asBoolean();
    }

    private static BusinessException invalid(String field) {
        return new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", field));
    }
}
