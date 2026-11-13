package com.mercury.backend.auth.service;

import java.util.List;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Component;

import com.mercury.backend.member.domain.Member;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/*
 * 세션 로그인·로그아웃 (API v2 0-4: 우리 서버 세션, JSESSIONID 쿠키)
 * 이메일 가입·이메일 로그인이 같이 쓰고, 나중에 카카오 로그인도 이걸 씀
 *
 * 로그인 = "이 세션의 주인은 회원 N번, 권한은 ROLE_USER" 라는 표(Authentication)를 세션에 저장
 *   → 다음 요청부터 Security가 세션에서 표를 꺼내 줌
 *   → 컨트롤러에서는 @AuthenticationPrincipal Long memberId 로 회원 번호를 받음 (비로그인이면 null)
 */
@Component
public class SessionLoginService {

    // 표를 세션(HttpSession)에 넣고 빼는 Spring Security 부품
    private final SecurityContextRepository contextRepository = new HttpSessionSecurityContextRepository();

    public void login(Member member, HttpServletRequest request, HttpServletResponse response) {
        // 1) 세션 고정 공격 막기: 로그인 전에 쓰던 세션 번호를 새 번호로 바꿈 (세션에 넣어 둔 값은 그대로)
        if (request.getSession(false) != null) {
            request.changeSessionId();
        }

        // 2) 표 만들기: 주인 = 회원 번호(Long), 비밀번호 칸 = null(이미 확인 끝), 권한 = ROLE_USER 또는 ROLE_ADMIN
        UsernamePasswordAuthenticationToken authentication = UsernamePasswordAuthenticationToken.authenticated(
                member.getId(), null,
                List.of(new SimpleGrantedAuthority("ROLE_" + member.getRole().name())));

        // 3) 표를 지금 요청에 붙이고 + 세션에 저장 (Spring Security 6부터는 직접 저장해야 다음 요청에 남음)
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        contextRepository.saveContext(context, request, response);
    }

    public void logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();   // 세션 통째로 버림 (인증 이메일 같은 다른 값도 같이 없어짐)
        }
        SecurityContextHolder.clearContext();
    }
}