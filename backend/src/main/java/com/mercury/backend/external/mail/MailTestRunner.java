package com.mercury.backend.external.mail;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.mercury.backend.global.exception.BusinessException;

import lombok.extern.slf4j.Slf4j;

/*
 * 개발용: 서버가 켜질 때 테스트 메일 한 통 보내기
 * app.mail.test-to 값을 줄 때만 생김(@ConditionalOnProperty). 평소에는 아예 없는 클래스처럼 동작
 *
 * 쓰는 법 (backend 폴더):
 *   .\mvnw spring-boot:run "-Dspring-boot.run.arguments=--app.mail.test-to=내메일@주소"
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.mail.test-to")
public class MailTestRunner implements ApplicationRunner {

    private final MailClient mailClient;
    private final String testTo;

    public MailTestRunner(MailClient mailClient, @Value("${app.mail.test-to}") String testTo) {
        this.mailClient = mailClient;
        this.testTo = testTo;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            mailClient.send(testTo, "[서로] 메일 보내기 확인", "서버에서 보낸 테스트 메일이에요. 이 메일이 보이면 메일 설정이 끝난 거예요.");
            log.info("테스트 메일 보내기 끝 (log 모드면 위 로그에만 찍힘)");
        } catch (BusinessException e) {
            log.warn("테스트 메일 실패. RESEND_API_KEY, MAIL_FROM, MAIL_MODE=smtp 를 확인하세요");   // 서버는 계속 켜져 있게 잡아 둠
        }
    }
}