package com.mercury.backend.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.member.domain.AgeGroup;
import com.mercury.backend.member.domain.Gender;
import com.mercury.backend.member.domain.Member;
import com.mercury.backend.member.repository.MemberRepository;
import com.mercury.backend.member.service.MemberService;

/*
 * [6.7] 본인 확인 판단 (API-AUTH-09)
 * 가짜는 MemberRepository(인터페이스)만. MemberService·PasswordEncoder는 진짜 (수빈 PC Mockito 규칙)
 */
class ReauthServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 27, 14, 0);

    private final MemberRepository memberRepository = mock(MemberRepository.class);
    private final PasswordEncoder encoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();
    private final ReauthService service = new ReauthService(new MemberService(memberRepository), encoder);

    private Member local(long id) {
        Member m = Member.createLocal("reader@example.com", encoder.encode("book1234"), "책읽는호롱이",
                Gender.FEMALE, AgeGroup.TWENTIES, true, NOW);
        ReflectionTestUtils.setField(m, "id", id);
        when(memberRepository.findById(id)).thenReturn(Optional.of(m));
        return m;
    }

    private Member kakao(long id, String kakaoId) {
        Member m = Member.createKakao(kakaoId, null, "카카오호롱이", Gender.MALE, AgeGroup.THIRTIES, true, NOW);
        ReflectionTestUtils.setField(m, "id", id);
        when(memberRepository.findById(id)).thenReturn(Optional.of(m));
        return m;
    }

    @Test
    void 비밀번호가_맞으면_통과() {
        local(1L);
        assertThatCode(() -> service.checkPassword(1L, "book1234")).doesNotThrowAnyException();
    }

    @Test
    void 비밀번호가_틀리면_400_PASSWORD_MISMATCH_잠금_횟수는_그대로() {
        Member m = local(1L);
        assertThatThrownBy(() -> service.checkPassword(1L, "wrong999"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.PASSWORD_MISMATCH);
        assertThat(m.getFailedLoginCount()).isZero();
    }

    @Test
    void 비로그인이나_탈퇴_회원은_401_LOGIN_REQUIRED() {
        assertThatThrownBy(() -> service.checkPassword(null, "book1234"))
                .extracting("errorCode").isEqualTo(ErrorCode.LOGIN_REQUIRED);
        when(memberRepository.findById(9L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.checkPassword(9L, "book1234"))
                .extracting("errorCode").isEqualTo(ErrorCode.LOGIN_REQUIRED);
    }

    @Test
    void 카카오_회원이_비밀번호로_확인하면_400() {
        kakao(2L, "12345");
        assertThatThrownBy(() -> service.checkPassword(2L, "anything1"))
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_INPUT);
    }

    @Test
    void 카카오_본인_확인은_같은_카카오_번호일_때만() {
        kakao(2L, "12345");
        local(1L);

        assertThat(service.isSameKakao(2L, "12345")).isTrue();
        assertThat(service.isSameKakao(2L, "99999")).isFalse();   // 다른 카카오 계정
        assertThat(service.isSameKakao(1L, "12345")).isFalse();   // 이메일 회원
        assertThat(service.isSameKakao(null, "12345")).isFalse(); // 비로그인
    }
}
