package com.mercury.backend.global.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

import com.mercury.backend.global.auth.SecurityErrorHandler;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpMethod;
/*
 * 로그인·권한·CSRF 설정 (API 목록 0-4, 0-5)
 * 로그인은 우리 서버 세션(JSESSIONID 쿠키). 로그인 API 자체는 5.5에서 만듦
 * CORS 설정 없음 (11/6 결정: Vite 프록시 / Nginx로 같은 주소)
 * POST·PUT·PATCH·DELETE는 CSRF 토큰 필요 (쿠키 XSRF-TOKEN → axios가 X-XSRF-TOKEN 헤더로 자동 전송)
 */
@Configuration
@RequiredArgsConstructor
public class SecurityConfig {

    private final SecurityErrorHandler securityErrorHandler;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // 1) CSRF: 쿠키로 토큰을 주고, 프론트(SPA)가 헤더로 돌려보내는 방식
                .csrf(csrf -> csrf.spa())

                // 2) 스프링 기본 로그인 화면·팝업은 안 씀 (로그인은 우리 API로)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)

                // 3) 주소별 권한 (0-5). 회원 전용 주소는 API를 만들 때마다 여기에 한 줄씩 더함
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/auth/logout").authenticated()   // AUTH-06 (5.5)
                        .anyRequest().permitAll())

                // 4) 로그인 안 함(401)·권한 없음(403)도 { success:false, ... } 모양으로
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(securityErrorHandler)
                        .accessDeniedHandler(securityErrorHandler));

        return http.build();
    }

    /** 비밀번호 암호화 (BCrypt). 저장 모양: {bcrypt}$2a$10$... */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }
}
