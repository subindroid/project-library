package com.mercury.backend.event.domain;

import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/*
 * 대상 나누기 (ERD v9 4-9, PGM-02 ①, 10/30 승은 확인). target 원문을 위에서부터 보고 처음 맞는 줄에서 멈춰요
 *  ① 학부모 → 성인  ② 어린이 단어 + 성인 단어 → 둘 다  ③ 어린이 단어만 → 어린이  ④ 성인 단어만 → 성인
 *  ⑤ N세 이상: N ≤ 7이면 둘 다, 크면 성인  ⑥ 누구나·시민·주민·이용자·관람객·회원·상이 → 둘 다
 * 아무 줄에도 안 맞으면 빈 값 → 화면은 '둘 다'로 보고(제안), 수집은 관리자에게 알림(E14)
 * 6.1 수집(E14)과 6.3 행사 조회가 같이 써요
 */
public final class TargetGroupRule {

    static final List<String> CHILD_WORDS = List.of("어린이", "초등", "유아", "아동", "영유아");
    static final List<String> ADULT_WORDS = List.of("성인", "일반", "50대", "학부모", "양육자", "청소년", "14세");
    static final List<String> ANYONE_WORDS = List.of("누구나", "시민", "주민", "이용자", "관람객", "회원", "상이");
    private static final Pattern AGE_OVER = Pattern.compile("(\\d+)\\s*세\\s*이상");

    private TargetGroupRule() {
    }

    public static Optional<TargetGroup> classify(String target) {
        if (target == null || target.isBlank()) {
            return Optional.empty();
        }
        if (target.contains("학부모")) {                                   // ①
            return Optional.of(TargetGroup.ADULT);
        }
        boolean child = CHILD_WORDS.stream().anyMatch(target::contains);
        boolean adult = ADULT_WORDS.stream().anyMatch(target::contains);
        if (child && adult) {                                              // ②
            return Optional.of(TargetGroup.BOTH);
        }
        if (child) {                                                       // ③
            return Optional.of(TargetGroup.CHILD);
        }
        if (adult) {                                                       // ④
            return Optional.of(TargetGroup.ADULT);
        }
        Matcher m = AGE_OVER.matcher(target);                              // ⑤
        if (m.find()) {
            return Optional.of(Integer.parseInt(m.group(1)) <= 7 ? TargetGroup.BOTH : TargetGroup.ADULT);
        }
        if (ANYONE_WORDS.stream().anyMatch(target::contains)) {            // ⑥
            return Optional.of(TargetGroup.BOTH);
        }
        return Optional.empty();
    }
}