package com.mercury.backend.notification.dto;

/*
 * [7.5] 여러 구독에 보낸 결과 합계 (notification_log의 숫자 3개)
 * target = 보내려고 한 수, success = 푸시 서버가 받은 수, fail = 나머지 (끝난 구독 gone도 실패에 포함)
 * gone = 그중 404·410이라 구독을 지운 수 (로그·확인용)
 */
public record PushSendResult(int target, int success, int fail, int gone) {

    public static final PushSendResult EMPTY = new PushSendResult(0, 0, 0, 0);

    public PushSendResult plus(PushSendResult o) {
        return new PushSendResult(target + o.target, success + o.success, fail + o.fail, gone + o.gone);
    }
}
