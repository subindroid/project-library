package com.mercury.backend.auth.service;

import java.io.Serializable;
import java.time.Duration;
import java.time.LocalDateTime;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;

import jakarta.servlet.http.HttpSession;

/*
 * [6.7] 본인 확인(API-AUTH-09)을 "언제, 누가" 했는지 세션에 적어 두고 검사하기
 * (VerifiedEmailSession·KakaoSession과 같은 방식: 세션 칸 하나 + static 메서드)
 *
 * 왜 회원 번호도 같이 적나?
 *   로그인(SessionLoginService.login)은 세션 번호만 바꾸고 세션 안의 값은 그대로 둬요.
 *   A가 본인 확인 → 로그아웃 없이 B로 로그인하면 "본인 확인함" 표시가 B에게 넘어갈 수 있어서,
 *   표시에 회원 번호를 넣고 "지금 로그인한 사람과 같은가"까지 봐요.
 *
 * 유효 시간 (API v2 AUTH-09 [제안] → 11/4 결정 로그 ⑩): 내 정보 수정 10분, 탈퇴 5분

 * mark(적기), require(검사), clear(지우기) 세 가지 static 메서드만 제공
 */
public final class ReauthSession {

    private static final String KEY = "REAUTH_AT";

    public static final Duration FOR_EDIT = Duration.ofMinutes(10);     // ME-02(프로필)·ME-04·ME-05
    public static final Duration FOR_WITHDRAW = Duration.ofMinutes(5);  // ME-03 탈퇴

    /* 세션에 넣는 모양. Serializable: 배포 서버는 세션을 DB에 저장해서(R2) 바이트로 바뀌어야 함 */
    public record Mark(Long memberId, LocalDateTime at) implements Serializable {
    }

    private ReauthSession() {
    }

    /* 본인 확인 성공: "회원 memberId가 now에 확인함" 적기 (전에 적힌 게 있으면 덮어씀) */
    public static void mark(HttpSession session, Long memberId, LocalDateTime now) {
        session.setAttribute(KEY, new Mark(memberId, now));
    }

    /*
     * 최근 validFor 안에 이 회원이 본인 확인을 했나. 아니면 403 REAUTH_REQUIRED
     * session이 null(세션 없음)이어도 REAUTH_REQUIRED
     */
    public static void require(HttpSession session, Long memberId, LocalDateTime now, Duration validFor) {
        if (!isValid(session, memberId, now, validFor)) {
            throw new BusinessException(ErrorCode.REAUTH_REQUIRED);
        }
    }

    static boolean isValid(HttpSession session, Long memberId, LocalDateTime now, Duration validFor) {
        if (session == null || memberId == null) {
            return false;
        }
        Object saved = session.getAttribute(KEY);
        if (!(saved instanceof Mark mark)) {          // 없거나 모양이 다르면 (instanceof + 이름 붙이기 = Java 16 문법)
            return false;
        }
        if (!memberId.equals(mark.memberId())) {      // 다른 사람이 해 둔 확인
            return false;
        }
        // 확인한 시각 + 유효 시간이 지금보다 뒤면 아직 유효 (딱 10분째 = 이미 지난 것으로 봄)
        return now.isBefore(mark.at().plus(validFor));
    }

    /* 탈퇴처럼 다 쓰고 나면 지우기 (탈퇴는 세션째 버리지만, 쓸 곳이 생길 때를 위해) */
    public static void clear(HttpSession session) {
        if (session != null) {
            session.removeAttribute(KEY);
        }
    }
}