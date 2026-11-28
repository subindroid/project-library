package com.mercury.backend.member.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Map;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.member.domain.AgeGroup;
import com.mercury.backend.member.domain.Gender;
import com.mercury.backend.member.domain.Member;
import com.mercury.backend.member.domain.ProfileColor;
import com.mercury.backend.member.domain.ProfileType;
import com.mercury.backend.member.domain.Provider;
import com.mercury.backend.member.dto.MeResponse;
import com.mercury.backend.member.dto.MeUpdateRequest;
import com.mercury.backend.member.repository.FavoriteLibraryRepository;
import com.mercury.backend.member.repository.MemberRepository;
import com.mercury.backend.notification.service.PushSubscriptionService;

import lombok.RequiredArgsConstructor;

/*
 * API-ME-01 내 정보, [6.7] ME-02 내 정보 수정, ME-03 탈퇴, [6.7 사진] ME-04·05의 DB 부분 (applyPhoto, removePhoto)
 * 본인 확인(REAUTH_REQUIRED) 검사는 세션을 보는 일이라 MeController가 먼저 해요. 여기는 값 검사·저장만
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MeService {

    private final MemberRepository memberRepository;
    private final NicknameService nicknameService;   // [6.7]
    private final FavoriteLibraryRepository favoriteLibraryRepository;   // [6.7] 탈퇴 때 즐겨찾기 지우기 (같은 member 패키지)
    private final PushSubscriptionService pushSubscriptionService;       // [6.7] 탈퇴 때 푸시 구독 지우기 (notification 패키지)
    private final Clock clock;                                           // [6.7] 탈퇴 시각
    private final ProfileImageStorage profileImageStorage;               // [6.7 사진] 내 사진 파일 지우기

    /* 비로그인(memberId null)·없는 회원·탈퇴 회원이면 null → 응답 data: null (11/4 확정: 401 아님) */
    public MeResponse getMe(Long memberId) {
        if (memberId == null) {
            return null;
        }
        return memberRepository.findById(memberId)
                .filter(m -> !m.isWithdrawn())
                .map(MeResponse::from)
                .orElse(null);
    }

    /*
     * [6.7] API-ME-02 보낸 칸만 바꾸기
     * 검사 순서: 닉네임 → 성별·연령대 → 프로필 종류 → 배경색 (하나라도 틀리면 아무것도 안 바뀜: 바꾸기 전에 다 검사)
     * 바꾼 값은 트랜잭션이 끝날 때 UPDATE (JPA 변경 감지: save를 안 불러도 됨)
     */
    @Transactional
    public MeResponse update(Long memberId, MeUpdateRequest request) {
        Member member = activeMember(memberId);
        String oldPhoto = member.photoUrl();           // [6.7 사진] 바꾸기 전 내 사진 주소 (없으면 null)

        // 1. 먼저 전부 검사 (중간에 틀리면 앞에서 바꾼 것만 남는 일이 없게)
        String nickname = request.nickname() == null ? null : nicknameService.validate(request.nickname(), memberId);
        if (request.gender() == Gender.ALL) {          // ALL은 인기 순위 전용 (가입 때와 같은 규칙)
            throw invalid("gender");
        }
        if (request.ageGroup() == AgeGroup.ALL) {
            throw invalid("ageGroup");
        }
        checkProfileType(member, request.profileType());
        String color = null;
        if (request.profileColor() != null) {
            color = ProfileColor.normalize(request.profileColor());
            if (color == null) {                       // 9개 밖의 색
                throw invalid("profileColor");
            }
        }

        // 2. 바꾸기 (null = 안 보낸 칸 → 그대로)
        if (nickname != null) {
            member.changeNickname(nickname);
        }
        if (request.gender() != null) {
            member.changeGender(request.gender());
        }
        if (request.ageGroup() != null) {
            member.changeAgeGroup(request.ageGroup());
        }
        if (request.profileType() != null) {
            member.changeProfileType(request.profileType());
        }
        if (color != null) {
            member.changeProfileColor(color);
        }
        member.changePush(request.pushEventEnabled(), request.pushPopularEnabled(), request.pushReviewEnabled());

        // 3. 지금 바로 DB에 보내 봄(flush): 검사와 저장 사이에 누가 같은 닉네임을 가져갔으면 UQ에 걸림 → 409
        //    (flush 안 하면 메서드가 끝난 뒤에 터져서 500이 돼요. 6.6 ReadingLogWriter와 같은 방법)
        try {
            memberRepository.flush();
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(ErrorCode.NICKNAME_DUPLICATED);
        }
        // [6.7 사진] 내 사진(PHOTO)에서 호롱이·카카오 등으로 바꿨으면 옛 사진 파일은 저장이 확정된 뒤 지움
        if (oldPhoto != null && member.photoUrl() == null) {
            profileImageStorage.deleteAfterCommit(oldPhoto);
        }
        return MeResponse.from(member);
    }

    /*
     * [6.7] API-ME-03 탈퇴 (ERD v9 4-1 "탈퇴 처리", 한 트랜잭션)
     * 1·2. member: withdrawn = TRUE + 개인정보 비우기 (Member.withdraw)
     * 3.   favorite_library·push_subscription 그 회원 줄 삭제 (행을 안 지우니 DB CASCADE가 안 일어나서 직접)
     * 4.   reading_log(별점·리뷰)는 그대로 → 리뷰 목록에서 "탈퇴한 회원"으로 보임 (ReviewResponse, 6.6)
     * 세션 끊기는 컨트롤러가 해요 (세션은 HTTP 쪽 일이라)
     * 중간에 오류가 나면 @Transactional이 1~3을 전부 되돌려요 (반쯤 탈퇴한 회원이 안 생김)
     */
    @Transactional
    public void withdraw(Long memberId) {
        Member member = activeMember(memberId);
        LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);   // DB DATETIME은 초까지라
        String oldPhoto = member.photoUrl();           // [6.7 사진] 탈퇴하면 사진 파일도 삭제 (ERD 4-1 2번)

        member.withdraw(now);
        favoriteLibraryRepository.deleteAllByMemberId(memberId);
        pushSubscriptionService.deleteAllOf(memberId);
        if (oldPhoto != null) {
            profileImageStorage.deleteAfterCommit(oldPhoto);
        }
    }

    /*
     * [6.7 사진] API-ME-04의 DB 부분: 새 사진 주소로 바꾸고, 전에 쓰던 내 사진 파일은 확정 뒤 지움
     * 사진 검사·파일 저장은 ProfileImageService가 이걸 부르기 전에 끝냄 (오래 걸리는 일을 트랜잭션 밖에서 하려고)
     */
    @Transactional
    public MeResponse.Profile applyPhoto(Long memberId, String imageUrl) {
        Member member = activeMember(memberId);
        String oldPhoto = member.photoUrl();
        member.changeToPhoto(imageUrl);
        if (oldPhoto != null) {
            profileImageStorage.deleteAfterCommit(oldPhoto);
        }
        return profileOf(member);
    }

    /* [6.7 사진] API-ME-05 내 사진 지우기 → 호롱이. 내 사진이 아니었으면 아무것도 안 바뀜 */
    @Transactional
    public MeResponse.Profile removePhoto(Long memberId) {
        Member member = activeMember(memberId);
        String oldPhoto = member.photoUrl();
        member.removePhoto();
        if (oldPhoto != null) {
            profileImageStorage.deleteAfterCommit(oldPhoto);
        }
        return profileOf(member);
    }

    /* [6.7 사진] 사진 올리기 전에 "탈퇴 안 한 회원인가"만 빠르게 (Moderation을 부르기 전에 막으려고) */
    public void checkActive(Long memberId) {
        activeMember(memberId);
    }

    private static MeResponse.Profile profileOf(Member member) {
        return MeResponse.from(member).profile();
    }

    /*
     * 프로필 종류 규칙 (API v2 ME-02)
     * - PHOTO는 여기서 못 바꿈 (사진 올리기 ME-04로만)
     * - KAKAO는 카카오 회원만
     */
    private static void checkProfileType(Member member, ProfileType type) {
        if (type == ProfileType.PHOTO) {
            throw invalid("profileType");
        }
        if (type == ProfileType.KAKAO && member.getProvider() != Provider.KAKAO) {
            throw invalid("profileType");
        }
    }

    /* 비로그인·탈퇴(다른 기기에서 탈퇴하고 세션만 남은 경우) → 401 LOGIN_REQUIRED */
    private Member activeMember(Long memberId) {
        if (memberId == null) {
            throw new BusinessException(ErrorCode.LOGIN_REQUIRED);
        }
        return memberRepository.findById(memberId)
                .filter(m -> !m.isWithdrawn())
                .orElseThrow(() -> new BusinessException(ErrorCode.LOGIN_REQUIRED));
    }

    private static BusinessException invalid(String field) {
        return new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", field));
    }
}
