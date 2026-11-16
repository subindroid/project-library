package com.mercury.backend.member.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.mercury.backend.readinglog.service.ForbiddenWordChecker;

/* 닉네임 모양(2~20자, 탈퇴회원_ 금지) 테스트. DB를 안 쓰는 부분만 */
class NicknameShapeTest {

    @Test
    void 두_글자부터_스무_글자까지() {
        assertThat(NicknameService.hasValidShape("호롱")).isTrue();
        assertThat(NicknameService.hasValidShape("가".repeat(20))).isTrue();
        assertThat(NicknameService.hasValidShape("호")).isFalse();
        assertThat(NicknameService.hasValidShape("가".repeat(21))).isFalse();
    }

    @Test
    void 앞뒤_공백은_빼고_센다() {
        assertThat(NicknameService.hasValidShape("  호  ")).isFalse();   // 공백 빼면 1글자
    }

    @Test
    void 탈퇴회원_으로_시작하면_안_된다() {
        assertThat(NicknameService.hasValidShape("탈퇴회원_12")).isFalse();
    }

    @Test
    void null이면_안_된다() {
        assertThat(NicknameService.hasValidShape(null)).isFalse();
    }

    @Test
    void 사칭_방지_단어가_들어_있으면_걸린다() {
        assertThat(ForbiddenWordChecker.containsAny("서로관리자", NicknameService.RESERVED_WORDS)).isTrue();
        assertThat(ForbiddenWordChecker.containsAny("관 리 자", NicknameService.RESERVED_WORDS)).isTrue();
        assertThat(ForbiddenWordChecker.containsAny("Admin123", NicknameService.RESERVED_WORDS)).isTrue();
        assertThat(ForbiddenWordChecker.containsAny("책읽는호롱이", NicknameService.RESERVED_WORDS)).isFalse();
    }

    @Test
    void 한글_영문_숫자만_된다() {
        assertThat(NicknameService.hasValidShape("책읽는호롱이")).isTrue();
        assertThat(NicknameService.hasValidShape("Reader2026")).isTrue();
        assertThat(NicknameService.hasValidShape("책 읽는 호롱이")).isFalse();   // 가운데 공백
        assertThat(NicknameService.hasValidShape("호롱이!")).isFalse();          // 특수문자
        assertThat(NicknameService.hasValidShape("호롱이📚")).isFalse();         // 이모지
        assertThat(NicknameService.hasValidShape("ㅋㅋ호롱")).isFalse();         // 자음만
        assertThat(NicknameService.hasValidShape("씨​발")).isFalse();      // 눈에 안 보이는 글자
    }
}