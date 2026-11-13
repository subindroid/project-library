package com.mercury.backend.external.mail;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;

import lombok.extern.slf4j.Slf4j;

/*
 * 메일 한 통 보내기 (Resend SMTP). 가입 인증 코드·비밀번호 찾기(5.5, 5.6)가 이걸 불러 씀
 *
 * app.mail.mode
 *   log  = 진짜로 안 보내고 서버 로그에 내용을 찍음 (기본값. RESEND_API_KEY 없는 PC에서도 가입 흐름을 해 볼 수 있게)
 *   smtp = Resend로 진짜 보냄 (키 있는 PC, 배포 서버)
 *
 * 보내기 실패(키 틀림, 연결 안 됨 등) → 502 EXTERNAL_API_ERROR
 */
@Slf4j
@Component
public class MailClient {

    private final JavaMailSender mailSender;   // spring-boot-starter-mail이 spring.mail.* 설정으로 만들어 줌
    private final String mode;
    private final String from;

    public MailClient(JavaMailSender mailSender,
            @Value("${app.mail.mode:log}") String mode,
            @Value("${app.mail.from:}") String from) {
        this.mailSender = mailSender;
        this.mode = mode;
        this.from = from;
    }

    public void send(String to, String subject, String text) {
        if (!"smtp".equals(mode)) {
            log.info("[메일 log 모드, 실제로 안 보냄] 받는 사람={} 제목={}\n{}", to, subject, text);
            return;
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);       // Resend에서 인증한 도메인 주소
        message.setTo(to);
        message.setSubject(subject);
        message.setText(text);

        try {
            mailSender.send(message);
        } catch (MailException e) {
            log.warn("메일 보내기 실패: {}", e.getMessage());   // 받는 사람 주소는 로그에 안 남김(개인정보)
            throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR);
        }
    }
}