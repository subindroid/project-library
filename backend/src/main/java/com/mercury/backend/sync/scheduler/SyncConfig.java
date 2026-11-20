package com.mercury.backend.sync.scheduler;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/*
 * [5.2b] @Scheduled(정해진 시각)와 @Async(뒤에서 돌리기)를 켜는 스위치
 * 공유 설정(global/config)을 안 건드리려고 sync 안에 따로 둠
 * 뒤에서 돌릴 때 쓰는 일꾼(스레드)은 Spring Boot가 기본으로 만들어 줘요(applicationTaskExecutor)
 */
@Configuration
@EnableScheduling
@EnableAsync
public class SyncConfig {
}