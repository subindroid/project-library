package com.mercury.backend.member.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;

import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.member.domain.AgeGroup;
import com.mercury.backend.member.domain.Gender;
import com.mercury.backend.member.domain.Member;
import com.mercury.backend.member.domain.ProfileType;
import com.mercury.backend.member.domain.Provider;
import com.mercury.backend.member.domain.Role;
import com.mercury.backend.member.repository.FavoriteLibraryRepository;
import com.mercury.backend.member.repository.MemberRepository;
import com.mercury.backend.notification.repository.PushSubscriptionRepository;
import com.mercury.backend.notification.service.PushSubscriptionService;

/*
 * [6.7] API-ME-03 탈퇴 (ERD v9 4-1 탈퇴 처리 표 그대로인지)
 * 가짜는 인터페이스 3개: MemberRepository, FavoriteLibraryRepository, PushSubscriptionRepository ([7.5] JdbcOperations에서 바뀜)
 */
class MeServiceWithdrawTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 27, 14, 0, 30);
    private static final Long ME = 1024L;

    @TempDir
    static Path uploadDir;   // [6.7 사진] 사진 파일 저장소용 임시 폴더 (static: 필드 초기화 때 쓰려고 클래스에 하나)

    private final MemberRepository memberRepository = mock(MemberRepository.class);
    private final FavoriteLibraryRepository favoriteRepository = mock(FavoriteLibraryRepository.class);
    private final ProfileImageStorage storage = new ProfileImageStorage(uploadDir.toString());
    private final PushSubscriptionRepository pushRepository = mock(PushSubscriptionRepository.class);
    private final Clock clock = Clock.fixed(ZonedDateTime.of(NOW, SEOUL).toInstant(), SEOUL);
    private final MeService service = new MeService(memberRepository, null,
            favoriteRepository, new PushSubscriptionService(pushRepository), clock, storage);

    private Member kakaoMember() {
        Member m = Member.createKakao("12345", "http://k.kakaocdn.net/p.jpg", "카카오호롱이",
                Gender.MALE, AgeGroup.THIRTIES, true, NOW.minusDays(30));
        ReflectionTestUtils.setField(m, "id", ME);
        ReflectionTestUtils.setField(m, "profileColor", "#F8C8C8");
        when(memberRepository.findById(ME)).thenReturn(Optional.of(m));
        return m;
    }

    @Test
    void 개인정보를_비우고_탈퇴_표시() {
        Member m = kakaoMember();
        service.withdraw(ME);

        assertThat(m.isWithdrawn()).isTrue();
        assertThat(m.getWithdrawnAt()).isEqualTo(NOW);
        assertThat(m.getProviderId()).isNull();
        assertThat(m.getEmail()).isNull();
        assertThat(m.getPassword()).isNull();
        assertThat(m.getProfileImageUrl()).isNull();
        assertThat(m.getProfileType()).isEqualTo(ProfileType.HORONGI);
        assertThat(m.getProfileColor()).isNull();
        assertThat(m.getNickname()).isEqualTo("탈퇴회원_1024");
    }

    @Test
    void 성별_연령대_가입방법_역할은_남긴다() {
        Member m = kakaoMember();
        service.withdraw(ME);

        assertThat(m.getGender()).isEqualTo(Gender.MALE);
        assertThat(m.getAgeGroup()).isEqualTo(AgeGroup.THIRTIES);
        assertThat(m.getProvider()).isEqualTo(Provider.KAKAO);
        assertThat(m.getRole()).isEqualTo(Role.USER);
    }

    @Test
    void 이메일_회원도_이메일_비밀번호가_비워진다() {
        Member m = Member.createLocal("reader@example.com", "{bcrypt}x", "책읽는호롱이",
                Gender.FEMALE, AgeGroup.TWENTIES, true, NOW.minusDays(3));
        ReflectionTestUtils.setField(m, "id", 7L);
        when(memberRepository.findById(7L)).thenReturn(Optional.of(m));

        service.withdraw(7L);
        assertThat(m.getEmail()).isNull();
        assertThat(m.getPassword()).isNull();
        assertThat(m.getNickname()).isEqualTo("탈퇴회원_7");
    }

    @Test
    void 즐겨찾기와_푸시_구독을_지운다() {
        kakaoMember();
        service.withdraw(ME);

        verify(favoriteRepository).deleteAllByMemberId(ME);
        verify(pushRepository).deleteAllByMemberId(ME);
    }

    @Test
    void 비로그인이나_이미_탈퇴면_401이고_아무것도_안_지움() {
        assertThatThrownBy(() -> service.withdraw(null))
                .extracting("errorCode").isEqualTo(ErrorCode.LOGIN_REQUIRED);

        Member m = kakaoMember();
        service.withdraw(ME);   // 한 번 탈퇴
        assertThatThrownBy(() -> service.withdraw(ME))   // 두 번째
                .extracting("errorCode").isEqualTo(ErrorCode.LOGIN_REQUIRED);
        assertThat(m.getNickname()).isEqualTo("탈퇴회원_1024");
        verify(favoriteRepository, times(1)).deleteAllByMemberId(anyLong());
    }

    @Test
    void 탈퇴_닉네임은_20자_안에_들어간다() {
        // member.nickname VARCHAR(20): "탈퇴회원_"(5자) + 번호. 번호가 15자리(천조)가 넘어야 넘쳐요
        assertThat(("탈퇴회원_" + Long.valueOf(999_999_999_999_999L)).length()).isEqualTo(20);
    }

    @Test
    void 비로그인이면_저장소를_아예_안_부름() {
        // 비로그인이면 저장소를 아예 안 불러요 (verify never = "한 번도 안 불렸나")
        assertThatThrownBy(() -> service.withdraw(null));
        verify(memberRepository, never()).findById(anyLong());
    }
}
