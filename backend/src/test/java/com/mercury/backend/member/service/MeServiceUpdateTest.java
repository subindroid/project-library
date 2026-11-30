package com.mercury.backend.member.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.member.domain.AgeGroup;
import com.mercury.backend.member.domain.Gender;
import com.mercury.backend.member.domain.Member;
import com.mercury.backend.member.domain.ProfileType;
import com.mercury.backend.member.dto.MeResponse;
import com.mercury.backend.member.dto.MeUpdateRequest;
import com.mercury.backend.member.repository.MemberRepository;
import com.mercury.backend.readinglog.repository.ForbiddenWordRepository;
import com.mercury.backend.readinglog.service.ForbiddenWordChecker;

/*
 * [6.7] API-ME-02 내 정보 수정 규칙
 * 가짜는 저장소(인터페이스) 2개만. NicknameService·ForbiddenWordChecker는 진짜
 */
class MeServiceUpdateTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 27, 14, 0);
    private static final Long ME = 7L;

    @TempDir
    static Path uploadDir;   // [6.7 사진] 사진 파일 저장소용 임시 폴더 (static: 필드 초기화 때 쓰려고 클래스에 하나)

    private final MemberRepository memberRepository = mock(MemberRepository.class);
    private final ProfileImageStorage storage = new ProfileImageStorage(uploadDir.toString());
    private final ForbiddenWordRepository forbiddenWordRepository = mock(ForbiddenWordRepository.class);
    private final MeService service = new MeService(memberRepository,
            new NicknameService(memberRepository, new ForbiddenWordChecker(forbiddenWordRepository)),
            null, null, null, storage);   // 탈퇴용 부품 3개는 null, [6.7 사진] 사진 파일 저장소는 임시 폴더

    MeServiceUpdateTest() {
        when(forbiddenWordRepository.findAll()).thenReturn(List.of());   // 금칙어 없음
    }

    private Member local() {
        Member m = Member.createLocal("reader@example.com", "{bcrypt}x", "책읽는호롱이",
                Gender.FEMALE, AgeGroup.TWENTIES, true, NOW);
        ReflectionTestUtils.setField(m, "id", ME);
        when(memberRepository.findById(ME)).thenReturn(Optional.of(m));
        return m;
    }

    private Member kakaoWithPhoto() {
        Member m = Member.createKakao("12345", "http://k.kakaocdn.net/p.jpg", "카카오호롱이",
                Gender.MALE, AgeGroup.THIRTIES, true, NOW);
        ReflectionTestUtils.setField(m, "id", ME);
        when(memberRepository.findById(ME)).thenReturn(Optional.of(m));
        return m;
    }

    /* 칸 8개 중 필요한 것만 채우는 도우미 */
    private static MeUpdateRequest req(String nickname, Gender gender, AgeGroup age, ProfileType type, String color) {
        return new MeUpdateRequest(nickname, gender, age, type, color, null, null, null);
    }

    @Test
    void 보낸_칸만_바뀐다() {
        Member m = local();
        MeResponse res = service.update(ME, req("새닉네임", null, AgeGroup.THIRTIES, null, null));

        assertThat(res.nickname()).isEqualTo("새닉네임");
        assertThat(res.ageGroup()).isEqualTo(AgeGroup.THIRTIES);
        assertThat(m.getGender()).isEqualTo(Gender.FEMALE);          // 안 보낸 칸은 그대로
    }

    @Test
    void 알림만_끄기() {
        Member m = local();
        service.update(ME, new MeUpdateRequest(null, null, null, null, null, null, false, null));

        assertThat(m.isPushPopularEnabled()).isFalse();
        assertThat(m.isPushEventEnabled()).isTrue();
        assertThat(m.isPushReviewEnabled()).isTrue();
    }

    @Test
    void 프로필_칸이_있는지_구분() {
        assertThat(req("a", null, null, null, null).touchesProfile()).isTrue();
        assertThat(req(null, null, null, null, "#FFFFFF").touchesProfile()).isTrue();
        assertThat(new MeUpdateRequest(null, null, null, null, null, true, null, null).touchesProfile()).isFalse();
    }

    @Test
    void 내_닉네임을_그대로_보내면_통과() {
        local();
        when(memberRepository.existsByNickname("책읽는호롱이")).thenReturn(true);   // DB에는 있지만 내 것
        assertThat(service.update(ME, req("책읽는호롱이", null, null, null, null)).nickname()).isEqualTo("책읽는호롱이");
    }

    @Test
    void 남이_쓰는_닉네임이면_409() {
        local();
        when(memberRepository.existsByNickname("남의닉네임")).thenReturn(true);
        assertThatThrownBy(() -> service.update(ME, req("남의닉네임", null, null, null, null)))
                .extracting("errorCode").isEqualTo(ErrorCode.NICKNAME_DUPLICATED);
    }

    @Test
    void 검사와_저장_사이에_누가_가져가면_409() {
        local();
        doThrow(new DataIntegrityViolationException("uq_member_nickname")).when(memberRepository).flush();
        assertThatThrownBy(() -> service.update(ME, req("새닉네임", null, null, null, null)))
                .extracting("errorCode").isEqualTo(ErrorCode.NICKNAME_DUPLICATED);
    }

    @Test
    void 하나라도_틀리면_아무것도_안_바뀜() {
        Member m = local();
        assertThatThrownBy(() -> service.update(ME, req("새닉네임", null, null, null, "#123456")))
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_INPUT);
        assertThat(m.getNickname()).isEqualTo("책읽는호롱이");
    }

    @Test
    void ALL은_못_고름() {
        local();
        assertThatThrownBy(() -> service.update(ME, req(null, Gender.ALL, null, null, null)))
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_INPUT);
        assertThatThrownBy(() -> service.update(ME, req(null, null, AgeGroup.ALL, null, null)))
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_INPUT);
    }

    @Test
    void 배경색은_9개만_소문자는_대문자로() {
        Member m = local();
        service.update(ME, req(null, null, null, ProfileType.NONE, "#bfddf5"));
        assertThat(m.getProfileType()).isEqualTo(ProfileType.NONE);
        assertThat(m.getProfileColor()).isEqualTo("#BFDDF5");
    }

    @Test
    void PHOTO는_여기서_못_바꾸고_KAKAO는_카카오_회원만() {
        local();
        assertThatThrownBy(() -> service.update(ME, req(null, null, null, ProfileType.PHOTO, null)))
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_INPUT);
        assertThatThrownBy(() -> service.update(ME, req(null, null, null, ProfileType.KAKAO, null)))
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_INPUT);
    }

    @Test
    void 카카오_사진에서_호롱이로_바꾸면_사진_주소를_비움() {
        Member m = kakaoWithPhoto();
        service.update(ME, req(null, null, null, ProfileType.HORONGI, "#F8C8C8"));
        assertThat(m.getProfileType()).isEqualTo(ProfileType.HORONGI);
        assertThat(m.getProfileImageUrl()).isNull();
    }

    @Test
    void 이미_KAKAO인데_KAKAO를_또_보내면_주소_그대로() {
        Member m = kakaoWithPhoto();
        service.update(ME, req(null, null, null, ProfileType.KAKAO, null));
        assertThat(m.getProfileImageUrl()).isEqualTo("http://k.kakaocdn.net/p.jpg");
    }

    @Test
    void 비로그인_탈퇴는_401() {
        assertThatThrownBy(() -> service.update(null, req("a", null, null, null, null)))
                .extracting("errorCode").isEqualTo(ErrorCode.LOGIN_REQUIRED);
        when(memberRepository.findById(9L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.update(9L, req("새닉네임", null, null, null, null)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.LOGIN_REQUIRED);
    }
}
