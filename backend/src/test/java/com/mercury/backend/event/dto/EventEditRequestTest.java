package com.mercury.backend.event.dto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;

import org.junit.jupiter.api.Test;

import com.mercury.backend.event.domain.TargetGroup;
import com.mercury.backend.global.exception.BusinessException;

import tools.jackson.databind.json.JsonMapper;

/* [8.2] ADM-13 요청 읽기: "안 보낸 칸"과 "null을 보낸 칸"을 구별하는지 */
class EventEditRequestTest {

    private final JsonMapper mapper = JsonMapper.builder().build();

    private EventEditRequest read(String json) {
        return EventEditRequest.from(mapper.readTree(json));
    }

    private Object fieldOf(String json) {
        try {
            read(json);
        } catch (BusinessException e) {
            return e.getDetail();
        }
        throw new AssertionError("400이 안 남");
    }

    @Test
    void 안_보낸_칸은_sent에_없다() {
        EventEditRequest r = read("""
                { "free": true }
                """);

        assertThat(r.sent()).containsExactly("free");
        assertThat(r.free()).isTrue();
        assertThat(r.has("targetGroup")).isFalse();
    }

    @Test
    void null을_보낸_칸은_sent에_있고_값은_null() {
        EventEditRequest r = read("""
                { "targetGroup": null, "free": null, "libraryId": null }
                """);

        assertThat(r.sent()).containsExactlyInAnyOrder("targetGroup", "free", "libraryId");
        assertThat(r.targetGroup()).isNull();
        assertThat(r.free()).isNull();
        assertThat(r.libraryId()).isNull();
    }

    @Test
    void 값을_다_읽는다() {
        EventEditRequest r = read("""
                { "libraryId": 12, "title": " 그림책 읽기 ", "timeText": "토 10:00", "targetGroup": "CHILD", "hidden": true }
                """);

        assertThat(r.libraryId()).isEqualTo(12L);
        assertThat(r.title()).isEqualTo("그림책 읽기");     // 앞뒤 공백 뺌
        assertThat(r.timeText()).isEqualTo("토 10:00");
        assertThat(r.targetGroup()).isEqualTo(TargetGroup.CHILD);
        assertThat(r.hidden()).isTrue();
    }

    @Test
    void 시간_원문은_빈_글자면_비우기() {
        assertThat(read("""
                { "timeText": "  " }
                """).timeText()).isNull();
    }

    @Test
    void 모양이_틀린_칸은_400() {
        assertThat(fieldOf("""
                { "title": "" }
                """)).isEqualTo(Map.of("field", "title"));               // 제목은 못 비움
        assertThat(fieldOf("""
                { "title": null }
                """)).isEqualTo(Map.of("field", "title"));
        assertThat(fieldOf("""
                { "free": "yes" }
                """)).isEqualTo(Map.of("field", "free"));
        assertThat(fieldOf("""
                { "hidden": null }
                """)).isEqualTo(Map.of("field", "hidden"));              // 숨김은 true/false만
        assertThat(fieldOf("""
                { "targetGroup": "KIDS" }
                """)).isEqualTo(Map.of("field", "targetGroup"));
        assertThat(fieldOf("""
                { "libraryId": "12" }
                """)).isEqualTo(Map.of("field", "libraryId"));           // 글자 "12"는 안 됨, 숫자만
        assertThat(fieldOf("""
                { "libraryId": 1.5 }
                """)).isEqualTo(Map.of("field", "libraryId"));
    }

    @Test
    void 제목은_300자까지() {
        assertThatThrownBy(() -> read("{ \"title\": \"" + "가".repeat(301) + "\" }"))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void 배열이나_글자는_400() {
        assertThat(fieldOf("[1,2]")).isEqualTo(Map.of("field", "body"));
    }
}
