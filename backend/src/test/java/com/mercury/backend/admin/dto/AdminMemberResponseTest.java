package com.mercury.backend.admin.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.mercury.backend.member.domain.AgeGroup;
import com.mercury.backend.member.domain.Gender;
import com.mercury.backend.member.domain.Member;

/* [QA TC-ADM05-01] 관리자 회원 목록 이메일 가리기 (REQ-ADM-05 보안) */
class AdminMemberResponseTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 7, 14, 0);

    @Test
    void 앞이_3글자_이상이면_앞_2글자만_보인다() {
        assertThat(AdminMemberResponse.maskEmail("abcdef@naver.com")).isEqualTo("ab***@naver.com");
        assertThat(AdminMemberResponse.maskEmail("abc@gmail.com")).isEqualTo("ab***@gmail.com");
    }

    @Test
    void 앞이_1_2글자면_1글자만_보인다() {
        assertThat(AdminMemberResponse.maskEmail("ab@naver.com")).isEqualTo("a***@naver.com");
        assertThat(AdminMemberResponse.maskEmail("a@naver.com")).isEqualTo("a***@naver.com");
    }

    @Test
    void 이메일이_없으면_null_그대로() {
        assertThat(AdminMemberResponse.maskEmail(null)).isNull();   // 카카오 회원·탈퇴 회원
    }

    @Test
    void 이상한_모양이면_전부_가린다() {
        assertThat(AdminMemberResponse.maskEmail("noatmark")).isEqualTo("***");
        assertThat(AdminMemberResponse.maskEmail("@naver.com")).isEqualTo("***");
    }

    @Test
    void 응답에는_원래_이메일이_안_들어간다() {
        Member m = Member.createLocal("subin1234@gmail.com", "{bcrypt}x", "수빈",
                Gender.FEMALE, AgeGroup.TWENTIES, false, NOW);
        ReflectionTestUtils.setField(m, "createdAt", NOW);   // DB에 저장 안 해서 직접 넣음

        AdminMemberResponse res = AdminMemberResponse.from(m);

        assertThat(res.email()).isEqualTo("su***@gmail.com");
        assertThat(res.toString()).doesNotContain("subin1234");   // 응답 어디에도 원문 없음
    }
}
