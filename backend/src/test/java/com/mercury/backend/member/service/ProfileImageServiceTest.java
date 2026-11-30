package com.mercury.backend.member.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import com.mercury.backend.external.openai.ModerationClient;
import com.mercury.backend.external.openai.ModerationResult;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.member.domain.AgeGroup;
import com.mercury.backend.member.domain.Gender;
import com.mercury.backend.member.domain.Member;
import com.mercury.backend.member.domain.ProfileType;
import com.mercury.backend.member.dto.MeResponse;
import com.mercury.backend.member.repository.FavoriteLibraryRepository;
import com.mercury.backend.member.repository.MemberRepository;
import com.mercury.backend.notification.repository.PushSubscriptionRepository;
import com.mercury.backend.notification.service.PushSubscriptionService;

/*
 * [6.7 사진] API-ME-04 흐름. 가짜는 인터페이스만: ModerationClient(진짜 OpenAI 대신), 저장소들
 * MockMultipartFile = 테스트용 "올린 파일" (스프링이 줌)
 */
class ProfileImageServiceTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 27, 15, 0);
    private static final Long ME = 7L;

    @TempDir
    Path uploadDir;

    private final MemberRepository memberRepository = mock(MemberRepository.class);
    private final ModerationClient moderation = mock(ModerationClient.class);

    private ProfileImageStorage storage;
    private ProfileImageService service;
    private Member member;

    private void setUp() {
        storage = new ProfileImageStorage(uploadDir.toString());
        MeService meService = new MeService(memberRepository, null,
                mock(FavoriteLibraryRepository.class), new PushSubscriptionService(mock(PushSubscriptionRepository.class)),
                Clock.fixed(ZonedDateTime.of(NOW, SEOUL).toInstant(), SEOUL), storage);
        service = new ProfileImageService(meService, new ProfileImageProcessor(), storage, moderation);
        member = Member.createLocal("reader@example.com", "{bcrypt}x", "책읽는호롱이",
                Gender.FEMALE, AgeGroup.TWENTIES, true, NOW);
        ReflectionTestUtils.setField(member, "id", ME);
        when(memberRepository.findById(ME)).thenReturn(Optional.of(member));
        when(moderation.checkImage(any(), anyString())).thenReturn(new ModerationResult(false, List.of()));
    }

    private static MockMultipartFile png(int w, int h) throws IOException {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        img.setRGB(0, 0, Color.RED.getRGB());
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        // (칸 이름, 원래 파일 이름, Content-Type, 내용)
        return new MockMultipartFile("file", "me.png", "image/png", out.toByteArray());
    }

    private long filesInUploadDir() throws IOException {
        Path dir = uploadDir.resolve("profile");
        if (!Files.exists(dir)) {
            return 0;
        }
        try (Stream<Path> files = Files.list(dir)) {
            return files.count();
        }
    }

    @Test
    void 통과하면_저장하고_PHOTO로() throws IOException {
        setUp();
        MeResponse.Profile p = service.upload(ME, png(400, 300));

        assertThat(p.type()).isEqualTo(ProfileType.PHOTO);
        assertThat(p.imageUrl()).startsWith("/uploads/profile/7_").endsWith(".jpg");
        assertThat(filesInUploadDir()).isEqualTo(1);
        verify(moderation).checkImage(any(), eq("image/jpeg"));   // 다듬은 jpg를 검사
    }

    @Test
    void 막히면_400_IMAGE_REJECTED_저장_안_함() throws IOException {
        setUp();
        when(moderation.checkImage(any(), anyString())).thenReturn(new ModerationResult(true, List.of("violence")));

        assertThatThrownBy(() -> service.upload(ME, png(100, 100)))
                .extracting("errorCode").isEqualTo(ErrorCode.IMAGE_REJECTED);
        assertThat(filesInUploadDir()).isZero();
        assertThat(member.getProfileType()).isEqualTo(ProfileType.HORONGI);   // 원래 프로필 그대로
    }

    @Test
    void Moderation이_안_되면_502_저장_안_함() throws IOException {
        setUp();
        when(moderation.checkImage(any(), anyString())).thenThrow(new BusinessException(ErrorCode.EXTERNAL_API_ERROR));

        assertThatThrownBy(() -> service.upload(ME, png(100, 100)))
                .extracting("errorCode").isEqualTo(ErrorCode.EXTERNAL_API_ERROR);
        assertThat(filesInUploadDir()).isZero();
    }

    @Test
    void 사진이_아니면_검사도_안_부르고_400() {
        setUp();
        MockMultipartFile text = new MockMultipartFile("file", "a.jpg", "image/jpeg", "hello".getBytes());

        assertThatThrownBy(() -> service.upload(ME, text))
                .extracting("errorCode").isEqualTo(ErrorCode.IMAGE_INVALID);
        verify(moderation, never()).checkImage(any(), anyString());
    }

    @Test
    void 파일이_없거나_비었거나_5MB가_넘으면_400() {
        setUp();
        assertThatThrownBy(() -> service.upload(ME, null))
                .extracting("errorCode").isEqualTo(ErrorCode.IMAGE_INVALID);
        assertThatThrownBy(() -> service.upload(ME, new MockMultipartFile("file", new byte[0])))
                .extracting("errorCode").isEqualTo(ErrorCode.IMAGE_INVALID);
        byte[] big = new byte[5 * 1024 * 1024 + 1];
        assertThatThrownBy(() -> service.upload(ME, new MockMultipartFile("file", "big.jpg", "image/jpeg", big)))
                .extracting("errorCode").isEqualTo(ErrorCode.IMAGE_INVALID);
    }

    @Test
    void 비로그인이면_파일을_보지도_않고_401() throws IOException {
        setUp();
        assertThatThrownBy(() -> service.upload(null, png(10, 10)))
                .extracting("errorCode").isEqualTo(ErrorCode.LOGIN_REQUIRED);
        verify(moderation, never()).checkImage(any(), anyString());
    }

    @Test
    void 두_번_올리면_파일은_마지막_하나만_남는다() throws IOException {
        setUp();
        service.upload(ME, png(100, 100));
        service.upload(ME, png(120, 100));
        assertThat(filesInUploadDir()).isEqualTo(1);
    }
}
