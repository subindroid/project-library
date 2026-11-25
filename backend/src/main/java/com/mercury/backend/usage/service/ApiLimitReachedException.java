package com.mercury.backend.usage.service;

import com.mercury.backend.usage.domain.ApiName;

/*
 * [6.5] 외부 API 오늘 몫을 다 씀. 오류(실패)와 구분하려고 따로 둔 예외
 * 예) 소장 조회는 이걸 받으면 status = SERVICE_LIMIT, 그 밖의 실패는 ERROR
 */
public class ApiLimitReachedException extends RuntimeException {

    private final ApiName apiName;

    public ApiLimitReachedException(ApiName apiName) {
        super(apiName + " 오늘 몫을 다 썼어요.");
        this.apiName = apiName;
    }

    public ApiName getApiName() {
        return apiName;
    }
}