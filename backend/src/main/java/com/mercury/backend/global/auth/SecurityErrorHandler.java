package com.mercury.backend.global.auth;

import java.io.IOException;

import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import com.mercury.backend.global.common.ApiResponse;
import com.mercury.backend.global.exception.ErrorBody;
import com.mercury.backend.global.exception.ErrorCode;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import tools.jackson.databind.json.JsonMapper;

/*
 * Security가 막은 요청을 우리 응답 모양으로 돌려줌 (API 목록 0-2, 0-5)
 * - 로그인 안 함 → 401 LOGIN_REQUIRED (프론트: 로그인 필요 팝업)
 * - 로그인은 했는데 권한 없음, CSRF 토큰 없음/틀림 → 403 FORBIDDEN
 * 컨트롤러에 닿기 전에 막혀서 GlobalExceptionHandler가 못 잡으니 여기서 직접 씀.
 */
@Component
@RequiredArgsConstructor
public class SecurityErrorHandler implements AuthenticationEntryPoint, AccessDeniedHandler {

    private final JsonMapper jsonMapper;

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
            AuthenticationException e) throws IOException {
        write(response, ErrorCode.LOGIN_REQUIRED);
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
            AccessDeniedException e) throws IOException {
        write(response, ErrorCode.FORBIDDEN);
    }

    private void write(HttpServletResponse response, ErrorCode errorCode) throws IOException {
        response.setStatus(errorCode.getStatus().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        jsonMapper.writeValue(response.getWriter(), ApiResponse.fail(ErrorBody.of(errorCode, null)));
    }
}
