package com.mercury.backend.library.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.mercury.backend.library.domain.LibraryStatus;
import com.mercury.backend.library.domain.LibraryType;
import com.mercury.backend.library.dto.CollectedLibrary;

/*
 * 지키는 칸(구·전화·홈페이지) 비교 테스트 (11/20)
 * 지난번 ext_detail(서울 원본)과 이번 서울 값을 비교해요. DB 없이 Map과 record만 써요
 */
class ProtectedDetailTest {

    /* 이번에 받은 서울 한 줄 (비교에 쓰는 칸만 의미 있음) */
    private static CollectedLibrary row(String districtCode, String phone, String homepage) {
        return new CollectedLibrary("1277", "테라스작은도서관", "서울특별시 강동구 고덕로97길 89", districtCode,
                phone, homepage, "09:00~18:00", "일요일", LibraryType.SMALL, LibraryStatus.OPEN,
                new BigDecimal("37.56"), new BigDecimal("127.17"), true, null, List.of(), "SUN", false, null);
    }

    /* 지난번 ext_detail JSON을 읽은 모양 */
    private static Map<String, Object> prev(String districtCode, String phone, String homepage) {
        Map<String, Object> m = new HashMap<>();   // Map.of는 null 값을 못 넣어서 HashMap
        m.put("districtCode", districtCode);
        m.put("phone", phone);
        m.put("homepage", homepage);
        return m;
    }

    @Test
    void 처음_수집이면_비교하지_않는다() {
        assertThat(LibrarySyncService.changedDetailFields(Map.of(), row("0010", "02-111-1111", null))).isEmpty();
    }

    @Test
    void 서울이_같은_값을_또_보내면_알림_없음() {
        // 우리 DB 전화가 02-441-5411(손으로 고침)이어도, 서울 원본끼리 같으면 조용히 넘어가요
        assertThat(LibrarySyncService.changedDetailFields(
                prev("0010", "02-111-1111", null), row("0010", "02-111-1111", null))).isEmpty();
    }

    @Test
    void 서울_전화가_바뀌면_전화() {
        assertThat(LibrarySyncService.changedDetailFields(
                prev("0010", "02-111-1111", null), row("0010", "02-441-5411", null))).containsExactly("전화");
    }

    @Test
    void 홈페이지가_생기거나_바뀌면_홈페이지() {
        assertThat(LibrarySyncService.changedDetailFields(
                prev("0010", "02-111-1111", null), row("0010", "02-111-1111", "terrace.kr"))).containsExactly("홈페이지");
    }

    @Test
    void 구_전화_홈페이지가_다_바뀌면_셋_다() {
        assertThat(LibrarySyncService.changedDetailFields(
                prev("0010", "02-111-1111", "a.kr"), row("0011", "02-222-2222", "b.kr")))
                .containsExactly("구", "전화", "홈페이지");
    }

    @Test
    void 지난번_JSON에_키가_없으면_그_칸은_비교하지_않는다() {
        Map<String, Object> old = new HashMap<>();
        old.put("districtCode", "0010");   // phone·homepage 키 없음 (옛 형식)
        assertThat(LibrarySyncService.changedDetailFields(old, row("0010", "02-222-2222", "b.kr"))).isEmpty();
    }
}