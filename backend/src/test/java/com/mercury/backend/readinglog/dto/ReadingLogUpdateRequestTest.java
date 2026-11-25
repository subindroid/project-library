package com.mercury.backend.readinglog.dto;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/* [6.6] LOG-03 요청: "안 보냄"과 "null을 보냄"을 구별하는지 (스프링이 쓰는 것과 같은 Jackson으로) */
class ReadingLogUpdateRequestTest {

    // 스프링 부트처럼 모르는 칸은 오류 없이 무시하게
    private final JsonMapper mapper = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    @Test
    void review_칸이_없으면_reviewSent는_false() {
        ReadingLogUpdateRequest r = mapper.readValue("{\"rating\":4}", ReadingLogUpdateRequest.class);
        assertThat(r.getRating()).isEqualTo(4);
        assertThat(r.reviewSent()).isFalse();
    }

    @Test
    void review가_null이면_reviewSent는_true() {
        ReadingLogUpdateRequest r = mapper.readValue("{\"review\":null}", ReadingLogUpdateRequest.class);
        assertThat(r.getRating()).isNull();
        assertThat(r.reviewSent()).isTrue();
        assertThat(r.getReview()).isNull();
    }

    @Test
    void review에_글이_있으면_그_글() {
        ReadingLogUpdateRequest r = mapper.readValue("{\"review\":\"다시 읽음\"}", ReadingLogUpdateRequest.class);
        assertThat(r.reviewSent()).isTrue();
        assertThat(r.getReview()).isEqualTo("다시 읽음");
    }

    @Test
    void reviewSent를_직접_보내도_안_바뀐다() {
        ReadingLogUpdateRequest r = mapper.readValue("{\"reviewSent\":true}", ReadingLogUpdateRequest.class);
        assertThat(r.reviewSent()).isFalse();
    }
}
