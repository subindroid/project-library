package com.mercury.backend.member.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;

import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.member.domain.AgeGroup;
import com.mercury.backend.member.domain.Gender;
import com.mercury.backend.member.domain.Member;
import com.mercury.backend.member.domain.ProfileType;
import com.mercury.backend.member.dto.MeResponse;
import com.mercury.backend.member.dto.MeUpdateRequest;
import com.mercury.backend.member.repository.FavoriteLibraryRepository;
import com.mercury.backend.member.repository.MemberRepository;
import com.mercury.backend.notification.repository.PushSubscriptionRepository;
import com.mercury.backend.notification.service.PushSubscriptionService;
import com.mercury.backend.readinglog.repository.ForbiddenWordRepository;
import com.mercury.backend.readinglog.service.ForbiddenWordChecker;

/*
 * [6.7 사진] MeService의 사진 부분: 새 사진으로 바꾸면 옛 사진 파일이 지워지는지, 호롱이로 바꾸거나 탈퇴해도 지워지는지
 * 파일은 @TempDir(임시 폴더)에 진짜로 만들어 보고, 트랜잭션 밖이라 deleteAfterCommit이 바로 지워요
 */
class MeServicePhotoTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 27, 15, 0);
    private static final Long ME = 7L;

    @TempDir
    Path uploadDir;

    private final MemberRepository memberRepository = mock(MemberRepository.class);
    private final ForbiddenWordRepository forbiddenWordRepository = mock(ForbiddenWordRepository.class);

    private ProfileImageStorage storage;
    private MeService service;

    private void setUp() {
        when(forbiddenWordRepository.findAll()).thenReturn(List.of());
        storage = new ProfileImageStorage(uploadDir.toString());
        service = new MeService(memberRepository,
                new NicknameService(memberRepository, new ForbiddenWordChecker(forbiddenWordRepository)),
                mock(FavoriteLibraryRepository.class), new PushSubscriptionService(mock(PushSubscriptionRepository.class)),
                Clock.fixed(ZonedDateTime.of(NOW, SEOUL).toInstant(), SEOUL), storage);
    }

    private Member member() {
        setUp();
        Member m = Member.createLocal("reader@example.com", "{bcrypt}x", "책읽는호롱이",
                Gender.FEMALE, AgeGroup.TWENTIES, true, NOW);
        ReflectionTestUtils.setField(m, "id", ME);
        when(memberRepository.findById(ME)).thenReturn(Optional.of(m));
        return m;
    }

    private boolean exists(String url) {
        return Files.exists(storage.toFile(url));
    }

    @Test
    void 사진을_바꾸면_옛_파일은_지워진다() {
        Member m = member();
        String first = storage.save(ME, new byte[] { 1 });
        service.applyPhoto(ME, first);
        String second = storage.save(ME, new byte[] { 2 });

        MeResponse.Profile p = service.applyPhoto(ME, second);

        assertThat(p.type()).isEqualTo(ProfileType.PHOTO);
        assertThat(p.imageUrl()).isEqualTo(second);
        assertThat(m.getProfileImageUrl()).isEqualTo(second);
        assertThat(exists(first)).isFalse();
        assertThat(exists(second)).isTrue();
    }

    @Test
    void 사진을_지우면_호롱이가_되고_파일도_없어진다() {
        Member m = member();
        String url = storage.save(ME, new byte[] { 1 });
        service.applyPhoto(ME, url);

        MeResponse.Profile p = service.removePhoto(ME);

        assertThat(p.type()).isEqualTo(ProfileType.HORONGI);
        assertThat(p.imageUrl()).isNull();
        assertThat(m.getProfileType()).isEqualTo(ProfileType.HORONGI);
        assertThat(exists(url)).isFalse();
    }

    @Test
    void 내_사진이_아니면_지우기를_눌러도_그대로() {
        Member m = member();
        service.update(ME, new MeUpdateRequest(null, null, null, ProfileType.NONE, "#FFFFFF", null, null, null));

        MeResponse.Profile p = service.removePhoto(ME);
        assertThat(p.type()).isEqualTo(ProfileType.NONE);
        assertThat(m.getProfileColor()).isEqualTo("#FFFFFF");
    }

    @Test
    void 내_사진에서_호롱이로_바꿔도_파일이_지워진다() {
        member();
        String url = storage.save(ME, new byte[] { 1 });
        service.applyPhoto(ME, url);

        service.update(ME, new MeUpdateRequest(null, null, null, ProfileType.HORONGI, null, null, null, null));
        assertThat(exists(url)).isFalse();
    }

    @Test
    void 닉네임만_바꾸면_사진은_그대로() {
        member();
        String url = storage.save(ME, new byte[] { 1 });
        service.applyPhoto(ME, url);

        service.update(ME, new MeUpdateRequest("새닉네임", null, null, null, null, null, null, null));
        assertThat(exists(url)).isTrue();
    }

    @Test
    void 탈퇴하면_사진_파일도_지워진다() {
        member();
        String url = storage.save(ME, new byte[] { 1 });
        service.applyPhoto(ME, url);

        service.withdraw(ME);
        assertThat(exists(url)).isFalse();
    }

    @Test
    void 탈퇴_회원은_사진을_못_올린다() {
        member();
        service.withdraw(ME);
        assertThatThrownBy(() -> service.applyPhoto(ME, "/uploads/profile/7_x.jpg"))
                .extracting("errorCode").isEqualTo(ErrorCode.LOGIN_REQUIRED);
        assertThatThrownBy(() -> service.checkActive(ME))
                .extracting("errorCode").isEqualTo(ErrorCode.LOGIN_REQUIRED);
    }
}
