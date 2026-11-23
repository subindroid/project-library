package com.mercury.backend.event.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Constructor;
import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.mercury.backend.event.domain.MatchStatus;
import com.mercury.backend.event.service.EventLibraryMatcher.Match;
import com.mercury.backend.library.domain.Library;

/* 행사 ↔ 도서관 연결 (E6). DB 없이 도서관 몇 개만 만들어서 확인 */
class EventLibraryMatcherTest {

    private final Library gaepo = library(1L, "개포도서관", "37.4890000", "127.0660000");
    private final Library gaepoHaneul = library(2L, "개포하늘꿈도서관", "37.4790000", "127.0500000");
    private final Library jeongdok = library(3L, "정독도서관", "37.5815000", "126.9835000");
    private final Library hopeA = library(4L, "희망문고", "37.5000000", "127.0000000");
    private final Library hopeB = library(5L, "희망문고", "37.6000000", "127.1000000");
    private final Library short3 = library(6L, "책쉼터", null, null);

    private final EventLibraryMatcher matcher = new EventLibraryMatcher(
            List.of(gaepo, gaepoHaneul, jeongdok, hopeA, hopeB, short3));

    @Test
    void 장소에_이름이_있으면_가장_긴_이름() {
        Match m = matcher.match(null, "강남구립 개포하늘꿈도서관 3층 강당", null, null);
        assertThat(m.status()).isEqualTo(MatchStatus.MATCHED);
        assertThat(m.library()).isSameAs(gaepoHaneul);                     // "개포도서관"이 아니라 더 긴 이름
    }

    @Test
    void 띄어쓰기가_달라도_찾는다() {
        assertThat(matcher.match(null, "정독 도서관 시청각실", null, null).library()).isSameAs(jeongdok);
    }

    @Test
    void 같은_이름이_둘이면_좌표가_가까운_곳() {
        Match m = matcher.match(null, "희망문고", new BigDecimal("37.5990000"), new BigDecimal("127.0990000"));
        assertThat(m.library()).isSameAs(hopeB);

        // 좌표가 없으면 어느 희망문고인지 모름 → 관리자에게
        Match unknown = matcher.match(null, "희망문고 2층", null, null);
        assertThat(unknown.status()).isEqualTo(MatchStatus.NOT_NEEDED);   // 장소에 '도서관'이 없어서 ④
        Match unknownLib = matcher.match(null, "희망문고 옆 꿈도서관", null, null);
        assertThat(unknownLib.status()).isEqualTo(MatchStatus.UNMATCHED);
    }

    @Test
    void 이름이_없으면_100m_안_도서관() {
        // 제목에 '도서관'이 있고, 행사 좌표가 정독도서관에서 북쪽으로 약 55m
        Match m = matcher.match("[정독도서관] 북촌 산책 독서", "북촌 한옥 마당",
                new BigDecimal("37.5820000"), new BigDecimal("126.9835000"));
        assertThat(m.status()).isEqualTo(MatchStatus.MATCHED);
        assertThat(m.library()).isSameAs(jeongdok);

        // 약 330m → 연결 안 함. 제목에 '도서관'이 있으니 관리자에게(③)
        Match far = matcher.match("[정독도서관] 북촌 산책 독서", "북촌 한옥 마당",
                new BigDecimal("37.5845000"), new BigDecimal("126.9835000"));
        assertThat(far.status()).isEqualTo(MatchStatus.UNMATCHED);
        assertThat(far.library()).isNull();
    }

    @Test
    void 도서관이라는_말이_없으면_좌표가_가까워도_연결_안_한다() {
        // [11/22] 실제 수집: "[서울책보고] 큐레이션 토크 / 서울책보고 라운지"가 옆 도서관에 붙었던 경우
        Match m = matcher.match("[서울책보고] 큐레이션 토크", "서울책보고 라운지",
                new BigDecimal("37.5820000"), new BigDecimal("126.9835000"));   // 정독도서관 55m
        assertThat(m.status()).isEqualTo(MatchStatus.NOT_NEEDED);
        assertThat(m.library()).isNull();
    }

    @Test
    void 도서관이라고_쓰였는데_못_찾으면_UNMATCHED() {
        Match m = matcher.match(null, "마포 어딘가 작은도서관", null, null);
        assertThat(m.status()).isEqualTo(MatchStatus.UNMATCHED);
        assertThat(m.library()).isNull();
    }

    @Test
    void 짧은_이름은_이름으로_안_찾는다() {
        assertThat(matcher.match(null, "책쉼터 카페", null, null).status()).isEqualTo(MatchStatus.NOT_NEEDED);
    }

    private static Library library(Long id, String name, String lat, String lng) {
        try {
            Constructor<Library> c = Library.class.getDeclaredConstructor();   // 엔티티 기본 생성자는 protected
            c.setAccessible(true);
            Library library = c.newInstance();
            ReflectionTestUtils.setField(library, "id", id);
            ReflectionTestUtils.setField(library, "name", name);
            ReflectionTestUtils.setField(library, "lat", lat == null ? null : new BigDecimal(lat));
            ReflectionTestUtils.setField(library, "lng", lng == null ? null : new BigDecimal(lng));
            return library;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
