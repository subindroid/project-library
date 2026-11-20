package com.mercury.backend.sync.collector;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/* 실패 메시지에서 API 키 가리기 (11/20). DB·네트워크 없이 돌아가요 */
class FailMessageTest {

    @Test
    void 정보나루_authKey는_가린다() {
        String m = FailMessage.of(new IllegalArgumentException(
                "Illegal character in scheme name at index 0: %3Chttp://data4library.kr/api%3E/hotTrend?searchDt=2026-11-19&authKey=abc123DEF&format=json"));

        assertThat(m).doesNotContain("abc123DEF").contains("authKey=***&format=json");
    }

    @Test
    void 공공데이터포털_ServiceKey는_가린다_대소문자_상관없이() {
        assertThat(FailMessage.mask("...getRestDeInfo?solYear=2026&ServiceKey=k%2Bey%3D&numOfRows=200"))
                .isEqualTo("...getRestDeInfo?solYear=2026&ServiceKey=***&numOfRows=200");
        assertThat(FailMessage.mask("x?serviceKey=zzz")).isEqualTo("x?serviceKey=***");
    }

    @Test
    void 서울_열린데이터는_경로의_키를_가린다() {
        assertThat(FailMessage.mask("I/O error on GET request for \"http://openapi.seoul.go.kr:8088/SEOULKEY123/json/SeoulPublicLibraryInfo/1/1000/\""))
                .isEqualTo("I/O error on GET request for \"http://openapi.seoul.go.kr:8088/***/json/SeoulPublicLibraryInfo/1/1000/\"");
    }

    @Test
    void 키가_없는_메시지는_그대로_메시지가_없으면_예외_이름() {
        assertThat(FailMessage.of(new IllegalStateException("받은 건수가 지난번보다 크게 줄었어요 (1157 → 900)")))
                .isEqualTo("받은 건수가 지난번보다 크게 줄었어요 (1157 → 900)");
        assertThat(FailMessage.of(new NullPointerException())).isEqualTo("NullPointerException");
    }
}
