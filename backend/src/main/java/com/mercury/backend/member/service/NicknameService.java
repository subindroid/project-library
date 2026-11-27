package com.mercury.backend.member.service;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;   

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.auth.dto.CheckResult.Result;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.member.repository.MemberRepository;
import com.mercury.backend.readinglog.service.ForbiddenWordChecker;

import lombok.RequiredArgsConstructor;

/*
 * 닉네임 규칙 (MEM-01, API-AUTH-08)
 * - 앞뒤 공백 뺀 뒤 한글(완성형)·영문·숫자만 2~20자
 * - "탈퇴회원_"으로 시작 금지 (탈퇴하면 닉네임이 탈퇴회원_{id}로 바뀜, MEM-05)
 * - 사칭 방지 단어(관리자·운영자 등) 금지 → 닉네임에만 (11/13 팀 결정 A안: 금칙어 테이블은 닉네임·리뷰 공통 욕설만)
 * - 금칙어 금지 → 같은 닉네임 금지
 * check()는 [확인] 버튼용(결과만 알려 줌), validate()는 가입 때(틀리면 오류를 던짐)
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NicknameService {

    static final String WITHDRAWN_PREFIX = "탈퇴회원_";

    /*
     * 쓸 수 있는 글자: 한글 완성형(가~힣), 영문, 숫자. 2~20자
     * 공백·특수문자·이모지·ㅋㅋ 같은 자음만·눈에 안 보이는 글자는 안 됨
     * (눈에 안 보이는 글자를 끼우면 금칙어 검사를 피할 수 있어서 막음)
     */
    static final Pattern ALLOWED = Pattern.compile("^[가-힣a-zA-Z0-9]{2,20}$");

    /*
     * 사칭 방지 단어 [제안]. 들어 있으면 FORBIDDEN (공백 빼고, 영어는 소문자로 비교 = 금칙어와 같은 규칙)
     * 예) "관 리 자", "서로관리자", "Admin123" → 막음
     * 리뷰에서는 "도서관 관리자 인터뷰"처럼 정상 문장에 나와서 금칙어 테이블에 안 넣고 여기에만 둠
     */
    static final List<String> RESERVED_WORDS = List.of("관리자", "운영자", "운영진", "admin");

    private final MemberRepository memberRepository;
    private final ForbiddenWordChecker forbiddenWordChecker;

    /* 가입 때 (아직 회원이 아님) */
    public Result check(String nickname) {
        return check(nickname, null);
    }

    /*
     * API-AUTH-08 [확인] 버튼: 결과만
     * myMemberId: 로그인한 회원 번호(비로그인 null). 내 닉네임을 그대로 넣으면 AVAILABLE (API v2 AUTH-08)
     */
    public Result check(String nickname, Long myMemberId) {
        if (!hasValidShape(nickname)) {
            return Result.INVALID;
        }
        String name = nickname.strip();
        if (myMemberId != null && isMyNickname(myMemberId, name)) {
            return Result.AVAILABLE;
        }
        if (ForbiddenWordChecker.containsAny(name, RESERVED_WORDS)
                || forbiddenWordChecker.containsForbiddenWord(name)) {
            return Result.FORBIDDEN;
        }
        if (memberRepository.existsByNickname(name)) {
            return Result.DUPLICATE;
        }
        return Result.AVAILABLE;
    }

    /* 가입 때: 문제가 있으면 오류. 화면이 [확인]을 건너뛰었거나 그 사이 누가 가져갔을 수 있어서 한 번 더 */
    public String validate(String nickname) {
        return validate(nickname, null);
    }

    /* [6.7] 내 정보 수정 때: 내 닉네임을 그대로 보내면 통과 (myMemberId = 로그인한 회원) */
    public String validate(String nickname, Long myMemberId) {
        switch (check(nickname, myMemberId)) {
            case INVALID -> throw new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", "nickname"));
            case FORBIDDEN -> throw new BusinessException(ErrorCode.FORBIDDEN_WORD);
            case DUPLICATE -> throw new BusinessException(ErrorCode.NICKNAME_DUPLICATED);
            case AVAILABLE -> { }
        }
        return nickname.strip();
    }

    private boolean isMyNickname(Long memberId, String name) {
        return memberRepository.findById(memberId)
                .map(m -> name.equals(m.getNickname()))
                .orElse(false);
    }

    /* 글자 종류·길이·탈퇴회원_ (DB 없이 볼 수 있는 것) */
    static boolean hasValidShape(String nickname) {
        if (nickname == null) {
            return false;
        }
        String name = nickname.strip();
        // 탈퇴회원_ 은 '_' 때문에 ALLOWED에서도 걸리지만, 이유를 남기려고 따로 둠
        return ALLOWED.matcher(name).matches() && !name.startsWith(WITHDRAWN_PREFIX);
    }
}