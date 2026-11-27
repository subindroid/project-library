package com.mercury.backend.member.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/* [6.7] 배경색 9개 */
class ProfileColorTest {

    @Test
    void 아홉_개이고_모두_DB_CHECK_모양() {
        assertThat(ProfileColor.CODES).hasSize(9).doesNotHaveDuplicates()
                .allMatch(c -> c.matches("^#[0-9A-F]{6}$"));   // schema.sql chk_member_profile_color와 같은 모양
    }

    @Test
    void 소문자로_와도_같은_색이면_대문자로() {
        assertThat(ProfileColor.normalize("#f8c8c8")).isEqualTo("#F8C8C8");
        assertThat(ProfileColor.normalize(" #4a4a4a ")).isEqualTo("#4A4A4A");
    }

    @Test
    void 아홉_개_밖이면_null() {
        assertThat(ProfileColor.normalize("#123456")).isNull();
        assertThat(ProfileColor.normalize("red")).isNull();
        assertThat(ProfileColor.normalize(null)).isNull();
    }
}
