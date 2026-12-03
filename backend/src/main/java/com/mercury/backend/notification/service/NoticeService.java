package com.mercury.backend.notification.service;

import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.notification.domain.Notice;
import com.mercury.backend.notification.dto.NoticeCreateRequest;
import com.mercury.backend.notification.dto.NoticeEditRequest;
import com.mercury.backend.notification.repository.NoticeRepository;

import lombok.RequiredArgsConstructor;

/*
 * [8.3] 공지 (notice 표는 notification 패키지만 만짐, 패키지 개편안 1104)
 *   누구나  : COMMON-05 목록·상세 (보이는 것만)
 *   관리자  : ADM-15 목록·상세·작성·수정·삭제 (숨긴 것도)
 * 서비스는 엔티티(Notice)를 돌려주고, JSON 모양은 컨트롤러 쪽 Response가 정해요 (8.2와 같은 방식)
 */
@Service
@RequiredArgsConstructor
public class NoticeService {

    static final int MAX_SIZE = 100;          // 한 번에 최대 100줄 (8.2 목록들과 같은 규칙)

    private final NoticeRepository noticeRepository;

    /* COMMON-05 GET /api/notices?page=&size= (홈은 page=0,size=1로 최신 1개) */
    @Transactional(readOnly = true)
    public Page<Notice> getPublicList(int page, int size) {
        checkPage(page, size);
        return noticeRepository.findByVisibleTrueOrderByCreatedAtDescIdDesc(PageRequest.of(page, size));
    }

    /* COMMON-05 GET /api/notices/{id}: 없거나 숨겼으면 404 NOTICE_NOT_FOUND */
    @Transactional(readOnly = true)
    public Notice getPublic(Long id) {
        return noticeRepository.findByIdAndVisibleTrue(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOTICE_NOT_FOUND));
    }

    /* ADM-15 GET /api/admin/notices?keyword=&page=&size= (숨긴 것도) */
    @Transactional(readOnly = true)
    public Page<Notice> adminSearch(String keyword, int page, int size) {
        checkPage(page, size);
        String trimmed = (keyword == null || keyword.isBlank()) ? null : keyword.strip();
        if (trimmed != null && trimmed.length() > 50) {
            throw invalid("keyword");
        }
        return noticeRepository.adminSearch(trimmed, PageRequest.of(page, size));
    }

    /* ADM-15 상세 (숨긴 것도). 2단계 공지 푸시도 이걸로 공지를 찾아요 */
    @Transactional(readOnly = true)
    public Notice get(Long id) {
        return noticeRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOTICE_NOT_FOUND));
    }

    /* ADM-15 작성 → 저장된 공지(번호·시각 채워진 것) */
    @Transactional
    public Notice create(NoticeCreateRequest req, Long adminId) {
        boolean visible = req.visible() == null || req.visible();     // 안 보냈으면 true
        // saveAndFlush: 지금 INSERT → id·created_at이 응답에 바로 들어감
        return noticeRepository.saveAndFlush(Notice.create(req.title().strip(), req.content().strip(), visible, adminId));
    }

    /* ADM-15 수정: 보낸 칸만. 아무것도 안 보냈거나 제목·본문을 빈 글자로 보내면 400 */
    @Transactional
    public Notice edit(Long id, NoticeEditRequest req, Long adminId) {
        if (req.isEmpty()) {
            throw invalid("body");
        }
        String title = stripOrNull(req.title(), "title");
        String content = stripOrNull(req.content(), "content");
        Notice notice = get(id);                                    // 없으면 404
        notice.edit(title, content, req.visible(), adminId);
        noticeRepository.flush();                                   // 지금 UPDATE → updated_at이 응답에 바로
        return notice;
    }

    /*
     * ADM-15 삭제 (진짜로 지움) [제안]
     * 이 공지로 보낸 알림 기록(notification_log.notice_id)은 DB가 NULL로 바꿔 줘요 (FK ON DELETE SET NULL) → 기록은 남음
     * 잠깐 내리기만 하려면 삭제 말고 visible=false
     */
    @Transactional
    public void delete(Long id) {
        noticeRepository.delete(get(id));
    }

    /* null(안 보냄)은 그대로 null, 글자가 있으면 앞뒤 공백 빼기, 빈 글자면 400 */
    private static String stripOrNull(String value, String field) {
        if (value == null) {
            return null;
        }
        if (value.isBlank()) {
            throw invalid(field);
        }
        return value.strip();
    }

    private static void checkPage(int page, int size) {
        if (page < 0) {
            throw invalid("page");
        }
        if (size < 1 || size > MAX_SIZE) {
            throw invalid("size");
        }
    }

    private static BusinessException invalid(String field) {
        return new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", field));
    }
}
