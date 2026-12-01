package com.mercury.backend.usage.repository;

import java.time.LocalDateTime;

/*
 * [7.4 보정] 오늘 줄의 숫자 두 개만 DB에서 바로 읽은 값 (엔티티가 아니라 그냥 값)
 * 엔티티(ApiUsageDaily)로 읽으면 한 요청 안에서 처음 읽은 숫자가 1차 캐시에 남아서,
 * increase(네이티브 +1) 뒤에 다시 읽어도 옛 숫자가 나와요 → 그래서 값만 읽어요
 */
public record TodayUsage(int callCount, LocalDateTime stoppedAt) {
}
