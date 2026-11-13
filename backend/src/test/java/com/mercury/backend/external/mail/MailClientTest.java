package com.mercury.backend.external.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;

/*
 * MailClient 테스트 (스프링 없이). 진짜 메일은 안 보내고, 가짜 JavaMailSender(mock)로 "보내려고 했는지"만 봄
 */
class MailClientTest {

    private final JavaMailSender mailSender = mock(JavaMailSender.class);   // 가짜: 부르면 아무 일도 안 하고 기록만 남김

    @Test
    void log_모드면_진짜로_안_보냄() {
        MailClient client = new MailClient(mailSender, "log", "no-reply@example.com");

        client.send("user@example.com", "제목", "본문");

        verify(mailSender, never()).send(any(SimpleMailMessage.class));     // send가 한 번도 안 불렸나
    }

    @Test
    void smtp_모드면_보내는_사람_받는_사람_제목_본문을_담아_보냄() {
        MailClient client = new MailClient(mailSender, "smtp", "no-reply@example.com");

        client.send("user@example.com", "[서로] 인증 코드", "123456");

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());                           // 넘긴 메일을 붙잡아서
        SimpleMailMessage sent = captor.getValue();
        assertThat(sent.getFrom()).isEqualTo("no-reply@example.com");
        assertThat(sent.getTo()).containsExactly("user@example.com");
        assertThat(sent.getSubject()).isEqualTo("[서로] 인증 코드");
        assertThat(sent.getText()).isEqualTo("123456");
    }

    @Test
    void 보내기_실패하면_EXTERNAL_API_ERROR() {
        MailClient client = new MailClient(mailSender, "smtp", "no-reply@example.com");
        doThrow(new MailSendException("연결 실패")).when(mailSender).send(any(SimpleMailMessage.class));

        assertThatThrownBy(() -> client.send("user@example.com", "제목", "본문"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.EXTERNAL_API_ERROR);
    }
}