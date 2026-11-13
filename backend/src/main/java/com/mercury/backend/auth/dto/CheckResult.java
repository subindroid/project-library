package com.mercury.backend.auth.dto;

/* 이메일·닉네임 확인 결과 (API-AUTH-07·08): { "result": "AVAILABLE" } */
public record CheckResult(Result result) {

    public enum Result {
        AVAILABLE,   // 쓸 수 있음
        DUPLICATE,   // 이미 누가 씀
        FORBIDDEN,   // 금칙어 (닉네임만)
        INVALID      // 모양이 틀림
    }

    public static CheckResult of(Result result) {
        return new CheckResult(result);
    }
}