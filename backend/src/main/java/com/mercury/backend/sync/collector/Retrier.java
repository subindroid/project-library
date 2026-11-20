package com.mercury.backend.sync.collector;

import java.util.function.Supplier;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;

/*
 * [6.4] 외부 API 한 번 부르기 + 실패하면 2번까지 다시 (10/29 결정: 60초 제한, 2회 재시도)
 * LibraryCollector 안에 있던 것과 같은 규칙을 새 수집기들이 같이 쓰려고 뺐어요
 * (LibraryCollector는 이미 테스트한 코드라 이번엔 안 건드림)
 */
@Component
class Retrier {

    static final int MAX_RETRY = 2;

    private final long waitMillis;

    Retrier(@Value("${sync.retry-wait-ms:5000}") long waitMillis) {
        this.waitMillis = waitMillis;
    }

    /* 다시 부른 횟수는 retries[0]에 더해요 (data_sync_log.retry_count = 이번 수집 전체 합) */
    <T> T call(String label, int[] retries, Supplier<T> call) {
        for (int attempt = 0; ; attempt++) {
            try {
                return call.get();
            } catch (BusinessException e) {          // 응답 없음·오류 코드 (키가 비었으면 IllegalStateException이라 다시 안 함)
                if (attempt >= MAX_RETRY) {
                    throw new IllegalStateException(label + " 받기 실패 (" + (attempt + 1) + "번 시도)");
                }
                retries[0]++;
                try {
                    Thread.sleep(waitMillis);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR);
                }
            }
        }
    }
}