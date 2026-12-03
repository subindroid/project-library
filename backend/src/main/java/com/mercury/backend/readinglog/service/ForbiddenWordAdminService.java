package com.mercury.backend.readinglog.service;

import java.util.Map;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.readinglog.domain.ForbiddenWord;
import com.mercury.backend.readinglog.repository.ForbiddenWordRepository;

import lombok.RequiredArgsConstructor;

/*
 * [8.3] 관리자 금칙어 A5 (API-ADM-21, ADM-06 ⑤). forbidden_word 표는 readinglog 패키지만 만짐
 *
 * 캐시가 없어요: ForbiddenWordChecker가 검사할 때마다 DB에서 다 읽어서(5.5 주석)
 *   → 여기서 추가·삭제하면 바로 다음 닉네임·리뷰 검사부터 적용돼요. "캐시 다시 읽기"(API v2 ADM-21 메모)는 할 일 없음
 *
 * 저장하는 글자 = ForbiddenWordChecker.normalize(입력) [제안]
 *   검사가 어차피 "공백 빼고 소문자"로 비교하니까, 저장도 그 모양으로 해 두면
 *   "바 보"와 "바보", "ADMIN"과 "admin"이 두 줄로 따로 들어가는 일이 없어요 (중복이면 409)
 */
@Service
@RequiredArgsConstructor
public class ForbiddenWordAdminService {

    static final int MAX_SIZE = 100;

    private final ForbiddenWordRepository forbiddenWordRepository;

    /* GET /api/admin/forbidden-words?keyword=&page=&size= */
    @Transactional(readOnly = true)
    public Page<ForbiddenWord> search(String keyword, int page, int size) {
        if (page < 0) {
            throw invalid("page");
        }
        if (size < 1 || size > MAX_SIZE) {
            throw invalid("size");
        }
        String k = (keyword == null || keyword.isBlank()) ? null : ForbiddenWordChecker.normalize(keyword);
        return forbiddenWordRepository.adminSearch(k, PageRequest.of(page, size));
    }

    /* POST: 정리한 글자가 비었으면 400, 이미 있으면 409 DUPLICATED {field:"word"} */
    @Transactional
    public ForbiddenWord add(String word, Long adminId) {
        String normalized = ForbiddenWordChecker.normalize(word);    // "  바 보 " → "바보", "ADMIN" → "admin"
        if (normalized.isEmpty() || normalized.length() > 50) {
            throw invalid("word");
        }
        if (forbiddenWordRepository.existsByWord(normalized)) {
            throw duplicated();
        }
        try {
            return forbiddenWordRepository.saveAndFlush(ForbiddenWord.create(normalized, adminId));
        } catch (DataIntegrityViolationException e) {
            throw duplicated();                                       // 거의 동시에 두 관리자가 같은 단어 → 늦은 쪽
        }
    }

    /* DELETE /{id}: 없으면 404 NOT_FOUND */
    @Transactional
    public void delete(Integer id) {
        ForbiddenWord w = forbiddenWordRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        forbiddenWordRepository.delete(w);
    }

    private static BusinessException duplicated() {
        return new BusinessException(ErrorCode.DUPLICATED, Map.of("field", "word"));
    }

    private static BusinessException invalid(String field) {
        return new BusinessException(ErrorCode.INVALID_INPUT, Map.of("field", field));
    }
}
