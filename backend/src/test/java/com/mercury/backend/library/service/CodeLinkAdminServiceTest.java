package com.mercury.backend.library.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.mercury.backend.global.config.TimeConfig;
import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.library.domain.ExternalSource;
import com.mercury.backend.library.domain.Library;
import com.mercury.backend.library.domain.LibraryCodeLink;
import com.mercury.backend.library.domain.LibrarySource;
import com.mercury.backend.library.domain.LibraryType;
import com.mercury.backend.library.domain.LinkStatus;
import com.mercury.backend.library.domain.MatchMethod;
import com.mercury.backend.library.domain.ReviewReason;
import com.mercury.backend.library.dto.CodeLinkAction;
import com.mercury.backend.library.dto.CodeLinkActionRequest;
import com.mercury.backend.library.repository.DistrictRepository;
import com.mercury.backend.library.repository.LibraryCodeLinkRepository;
import com.mercury.backend.library.repository.LibraryRepository;

import tools.jackson.databind.json.JsonMapper;

/*
 * [8.2] API-ADM-11 코드 연결 처리 5가지
 * 가짜는 저장소(인터페이스) 3개만. JsonMapper·시계는 진짜
 */
class CodeLinkAdminServiceTest {

    private static final Long ADMIN = 1L;
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 1, 10, 0);
    private static final String DETAIL = """
            {"phone":"02-333-4444","homepage":null,"hours":"평일 09:00~18:00","closed":"매주 월요일",
             "libraryType":"SMALL","districtCode":"0011"}
            """;

    private final LibraryCodeLinkRepository codeLinkRepository = mock(LibraryCodeLinkRepository.class);
    private final LibraryRepository libraryRepository = mock(LibraryRepository.class);
    private final DistrictRepository districtRepository = mock(DistrictRepository.class);
    private final CodeLinkAdminService service = new CodeLinkAdminService(codeLinkRepository, libraryRepository,
            districtRepository, JsonMapper.builder().build(),
            Clock.fixed(NOW.atZone(TimeConfig.SEOUL).toInstant(), TimeConfig.SEOUL));

    /* 서울 새 일련번호 후보 (도서관 없음, SUGGESTED + NEW_CODE) */
    private LibraryCodeLink newCode(Long id) {
        LibraryCodeLink link = LibraryCodeLink.newSeoulCode("9001", MatchMethod.MANUAL, "새솔작은도서관",
                "서울특별시 마포구 새솔로 1", new BigDecimal("37.55"), new BigDecimal("126.91"), DETAIL, NOW.minusDays(1));
        ReflectionTestUtils.setField(link, "id", id);
        when(codeLinkRepository.findWithLibraryById(id)).thenReturn(Optional.of(link));
        return link;
    }

    /* 연결돼 있는데 서울 값이 바뀐 줄 (CONFIRMED + CHANGED) */
    private LibraryCodeLink changed(Long id, Library library) {
        LibraryCodeLink link = newCode(id);
        link.confirm(library, false, ADMIN, NOW.minusDays(30));
        link.recordSeen("마포중앙도서관(새이름)", "서울특별시 마포구 바뀐로 9", new BigDecimal("37.56"),
                new BigDecimal("126.92"), DETAIL, List.of(), NOW);
        return link;
    }

    private static CodeLinkActionRequest req(CodeLinkAction action) {
        return new CodeLinkActionRequest(action, null);
    }

    private static Object detailOf(Runnable r) {
        try {
            r.run();
        } catch (BusinessException e) {
            return e.getErrorCode() + " " + e.getDetail();
        }
        throw new AssertionError("오류가 안 남");
    }

    // ---- CONFIRM ----

    @Test
    void 서울_새_코드를_승인하면_도서관이_새로_생긴다() {
        LibraryCodeLink link = newCode(10L);
        when(districtRepository.findById("0011")).thenReturn(Optional.of(LibraryFixtures.district("0011", "마포구")));
        when(libraryRepository.save(any(Library.class))).thenAnswer(inv -> inv.getArgument(0));

        service.handle(10L, req(CodeLinkAction.CONFIRM), ADMIN);

        Library created = link.getLibrary();
        assertThat(created.getSource()).isEqualTo(LibrarySource.SEOUL);
        assertThat(created.getName()).isEqualTo("새솔작은도서관");
        assertThat(created.getLibraryType()).isEqualTo(LibraryType.SMALL);
        assertThat(created.getPhone()).isEqualTo("02-333-4444");
        assertThat(created.getHomepageUrl()).isNull();
        assertThat(created.getHoursRaw()).isEqualTo("평일 09:00~18:00");
        assertThat(created.isHoursParseOk()).isFalse();             // 해석은 다음 수집 때
        assertThat(link.getStatus()).isEqualTo(LinkStatus.CONFIRMED);
        assertThat(link.getReviewReason()).isNull();
        assertThat(link.getConfirmedAt()).isEqualTo(NOW);
        assertThat(link.getUpdatedBy()).isEqualTo(ADMIN);
    }

    @Test
    void 구를_모르는_새_코드는_승인_안_되고_400() {
        LibraryCodeLink link = newCode(10L);
        when(districtRepository.findById("0011")).thenReturn(Optional.empty());

        assertThat(detailOf(() -> service.handle(10L, req(CodeLinkAction.CONFIRM), ADMIN)))
                .isEqualTo("INVALID_INPUT " + Map.of("field", "districtCode"));
        assertThat(link.getStatus()).isEqualTo(LinkStatus.SUGGESTED);
        verify(libraryRepository, never()).save(any());
    }

    @Test
    void 이미_확정된_줄은_CONFIRM_못_한다() {
        changed(10L, LibraryFixtures.library(3L, "마포중앙도서관"));

        assertThat(detailOf(() -> service.handle(10L, req(CodeLinkAction.CONFIRM), ADMIN)))
                .isEqualTo("INVALID_INPUT " + Map.of("field", "action"));
    }

    // ---- CHANGE ----

    @Test
    void 다른_도서관에_붙이면_MANUAL로_확정() {
        LibraryCodeLink link = newCode(10L);
        Library target = LibraryFixtures.library(120L, "성미산작은도서관");
        when(libraryRepository.findById(120L)).thenReturn(Optional.of(target));

        service.handle(10L, new CodeLinkActionRequest(CodeLinkAction.CHANGE, 120L), ADMIN);

        assertThat(link.getLibrary()).isSameAs(target);
        assertThat(link.getMatchMethod()).isEqualTo(MatchMethod.MANUAL);
        assertThat(link.getStatus()).isEqualTo(LinkStatus.CONFIRMED);
    }

    @Test
    void 이미_서울_코드가_붙은_도서관이면_409() {
        LibraryCodeLink link = newCode(10L);
        when(libraryRepository.findById(120L)).thenReturn(Optional.of(LibraryFixtures.library(120L, "성미산")));
        when(codeLinkRepository.existsByLibraryIdAndSourceAndIdNot(120L, ExternalSource.SEOUL, 10L)).thenReturn(true);

        assertThatThrownBy(() -> service.handle(10L, new CodeLinkActionRequest(CodeLinkAction.CHANGE, 120L), ADMIN))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.CODE_LINK_TAKEN);
        assertThat(link.getLibrary()).isNull();
    }

    @Test
    void CHANGE에_도서관_번호가_없으면_400_없는_도서관이면_404() {
        newCode(10L);
        when(libraryRepository.findById(777L)).thenReturn(Optional.empty());

        assertThat(detailOf(() -> service.handle(10L, req(CodeLinkAction.CHANGE), ADMIN)))
                .isEqualTo("INVALID_INPUT " + Map.of("field", "libraryId"));
        assertThatThrownBy(() -> service.handle(10L, new CodeLinkActionRequest(CodeLinkAction.CHANGE, 777L), ADMIN))
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.LIBRARY_NOT_FOUND);
    }

    // ---- REJECT ----

    @Test
    void 거절하면_연결이_풀리고_도서관은_그대로() {
        Library library = LibraryFixtures.library(3L, "마포중앙도서관");
        LibraryCodeLink link = changed(10L, library);

        service.handle(10L, req(CodeLinkAction.REJECT), ADMIN);

        assertThat(link.getStatus()).isEqualTo(LinkStatus.REJECTED);
        assertThat(link.getLibrary()).isNull();
        assertThat(link.getReviewReason()).isNull();
        assertThat(library.isActive()).isTrue();                    // 숨기지 않음
    }

    // ---- ACKNOWLEDGE ----

    @Test
    void 확인만_하면_사유만_지워지고_도서관_값은_그대로() {
        Library library = LibraryFixtures.library(3L, "마포중앙도서관");
        LibraryCodeLink link = changed(10L, library);
        assertThat(link.getReviewReason()).isEqualTo(ReviewReason.CHANGED);

        service.handle(10L, req(CodeLinkAction.ACKNOWLEDGE), ADMIN);

        assertThat(link.getReviewReason()).isNull();
        assertThat(library.getName()).isEqualTo("마포중앙도서관");
    }

    @Test
    void 후보는_확인만_할_수_없다() {
        newCode(10L);

        assertThat(detailOf(() -> service.handle(10L, req(CodeLinkAction.ACKNOWLEDGE), ADMIN)))
                .isEqualTo("INVALID_INPUT " + Map.of("field", "action"));
    }

    // ---- APPLY ----

    @Test
    void 바뀐_값을_승인하면_도서관에_덮어쓴다() {
        Library library = LibraryFixtures.library(3L, "마포중앙도서관");
        LibraryCodeLink link = changed(10L, library);
        when(districtRepository.findById("0011")).thenReturn(Optional.of(LibraryFixtures.district("0011", "마포구")));

        service.handle(10L, req(CodeLinkAction.APPLY), ADMIN);

        assertThat(library.getName()).isEqualTo("마포중앙도서관(새이름)");
        assertThat(library.getAddress()).isEqualTo("서울특별시 마포구 바뀐로 9");
        assertThat(library.getLat()).isEqualByComparingTo("37.56");
        assertThat(library.getPhone()).isEqualTo("02-333-4444");
        assertThat(library.getHomepageUrl()).isNull();              // 서울 값이 null → 지움
        assertThat(library.getUpdatedBy()).isEqualTo(ADMIN);
        assertThat(link.getReviewReason()).isNull();
    }

    @Test
    void CHANGED가_아니면_APPLY_못_한다() {
        newCode(10L);

        assertThat(detailOf(() -> service.handle(10L, req(CodeLinkAction.APPLY), ADMIN)))
                .isEqualTo("INVALID_INPUT " + Map.of("field", "action"));
    }

    @Test
    void 없는_줄은_404() {
        when(codeLinkRepository.findWithLibraryById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.handle(99L, req(CodeLinkAction.REJECT), ADMIN))
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.NOT_FOUND);
    }

    @Test
    void 목록_크기_검사() {
        assertThatThrownBy(() -> service.needReview(null, null, 0, 101)).isInstanceOf(BusinessException.class);
    }
}
