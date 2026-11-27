package com.mercury.backend.member.domain;

import java.util.List;
import java.util.Locale;

/*
 * [6.7] 프로필 배경색 9개 (MEM-04 ④, ERD v9 4-1 배경색 표)
 * DB에는 코드만 저장(member.profile_color CHAR(7)), 색 이름은 이 표로 (색 테이블은 안 만듦: 9개 고정, 11/2 수빈)
 * 코드는 노션 결정 로그 "9색 코드는 Figma S8-1 기준" 그대로 (검정 #4A4A4A는 승은 ProfileAvatar.jsx와 같음)
 * 화면(승은)도 같은 9개를 써야 해요. 여기 없는 코드는 서버가 400으로 막아요
 */
public final class ProfileColor {

    public static final List<String> CODES = List.of(
            "#F8C8C8",   // 1 파스텔 빨강
            "#FAD9B8",   // 2 파스텔 주황
            "#FAF0B5",   // 3 파스텔 노랑
            "#CDEBC6",   // 4 파스텔 초록
            "#BFDDF5",   // 5 파스텔 파랑
            "#C5CBEF",   // 6 파스텔 남색
            "#DCCBEF",   // 7 파스텔 보라
            "#FFFFFF",   // 8 흰색
            "#4A4A4A");  // 9 검정

    private ProfileColor() {
    }

    /*
     * 9개 중 하나면 대문자로 맞춘 코드, 아니면 null
     * 예) "#f8c8c8" → "#F8C8C8" (소문자로 와도 같은 색), "#123456" → null, null → null
     */
    public static String normalize(String code) {
        if (code == null) {
            return null;
        }
        String upper = code.strip().toUpperCase(Locale.ROOT); // Locale.ROOT: 어느 나라 설정 PC에서든 같은 결과
        return CODES.contains(upper) ? upper : null;
    }
}