package com.mercury.backend.global.config;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/*
 * "지금 시각"을 한 곳에서 주는 시계 (5.4)
 * - 서비스가 LocalDateTime.now()를 직접 부르지 않고 이 Clock을 받아 씀
 * - 이유: 테스트에서 시계를 "토요일 21:30"처럼 고정할 수 있게 + 서버가 어느 나라에 있든 서울 시각으로 계산
 */
@Configuration 
public class TimeConfig {
    public static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    @Bean 
    public Clock clock() {
        return Clock.system(SEOUL);
    }
}