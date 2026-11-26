package com.mercury.backend.ai.service;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.springframework.stereotype.Component;

import com.mercury.backend.ai.dto.AiBookPick;
import com.mercury.backend.external.kakao.KakaoBookClient;
import com.mercury.backend.external.kakao.KakaoBookDoc;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/*
 * [7.1] AI가 고른 7~8권을 카카오 책 검색으로 "동시에" 확인 (AI-05 ④ "병렬 조회", 1번에 최대 8건)
 * 한 권에 카카오 1번(제목 검색 10건) → BookMatchRule로 맞는 책 하나
 * 다 합쳐 WAIT_SECONDS까지만 기다려요. 늦은 책·카카오 오류인 책은 "버림"으로 (전체를 실패로 만들지 않음)
 * 6.5 HoldingService와 같은 방법: 가상 스레드 + CompletableFuture + 남은 시간만큼 get
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class BookMatcher {

    static final int SEARCH_SIZE = 10;          // 제목 검색에서 볼 책 수 (v3와 같음)
    static final long WAIT_SECONDS = 8;         // [제안] AI 50초 + 카카오 8초 = 화면 60초 안
    private static final ExecutorService EXECUTOR = Executors.newVirtualThreadPerTaskExecutor();

    private final KakaoBookClient kakaoBookClient;

    /* 확인 결과 한 권: doc = 맞은 카카오 책 (없으면 null), reason = 버린 이유 (통과면 null) */
    public record Verdict(AiBookPick pick, KakaoBookDoc doc, String reason) {
        public boolean passed() {
            return doc != null;
        }
    }

    /* AI 순서 그대로 돌려줘요 (같은 책을 두 번 줘도 두 줄. 중복은 부르는 쪽이 ISBN으로 걸러요) */
    public List<Verdict> match(List<AiBookPick> picks) {
        List<CompletableFuture<List<KakaoBookDoc>>> running = new ArrayList<>();
        for (AiBookPick pick : picks) {
            running.add(CompletableFuture.supplyAsync(
                    () -> kakaoBookClient.searchByTitle(pick.title(), SEARCH_SIZE), EXECUTOR));
        }

        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT_SECONDS);
        List<Verdict> verdicts = new ArrayList<>();
        for (int i = 0; i < picks.size(); i++) {
            AiBookPick pick = picks.get(i);
            CompletableFuture<List<KakaoBookDoc>> future = running.get(i);
            long left = Math.max(0, deadline - System.nanoTime());     // 남은 시간 (다 합쳐 8초)
            try {
                List<KakaoBookDoc> docs = future.get(left, TimeUnit.NANOSECONDS);
                verdicts.add(BookMatchRule.pickBest(pick, docs)
                        .map(doc -> new Verdict(pick, doc, null))
                        .orElseGet(() -> new Verdict(pick, null, "카카오에 없음")));
            } catch (TimeoutException ex) {
                future.cancel(true);
                verdicts.add(new Verdict(pick, null, "카카오 시간 초과"));
            } catch (ExecutionException ex) {
                log.warn("카카오 확인 실패 ({}): {}", pick.title(), ex.getCause().getClass().getSimpleName());
                verdicts.add(new Verdict(pick, null, "카카오 오류"));
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                verdicts.add(new Verdict(pick, null, "카카오 오류"));
            }
        }
        return verdicts;
    }
}
