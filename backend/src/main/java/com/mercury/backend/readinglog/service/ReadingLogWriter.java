package com.mercury.backend.readinglog.service;

import java.time.LocalDateTime;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.global.exception.BusinessException;
import com.mercury.backend.global.exception.ErrorCode;
import com.mercury.backend.member.domain.Member;
import com.mercury.backend.readinglog.domain.ReadingLog;
import com.mercury.backend.readinglog.dto.MyReadingLogResponse;
import com.mercury.backend.readinglog.repository.ReadingLogRepository;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;

/*
 * [6.6] reading_log에 쓰는 일 (메서드마다 짧은 트랜잭션)
 * 6.5 BookWriter와 같은 생각: 카카오를 부를 수도 있는 ReadingLogService에는 @Transactional을 안 붙이고,
 * DB에 쓰는 순간만 여기서 트랜잭션을 열어요 (외부 API를 기다리는 동안 DB 연결을 붙잡지 않게)
 * 값 검사는 ReadingLogService가 끝내고 넘겨줘요
 */
@Service
@RequiredArgsConstructor
@Transactional
public class ReadingLogWriter {

    private final ReadingLogRepository readingLogRepository;
    private final EntityManager entityManager;

    /*
     * LOG-02 새 기록 저장
     * getReference: 회원 줄을 SELECT 하지 않고 "번호만 든 대리 객체"를 만들어 줘요
     *   → member 패키지의 Repository를 직접 쓰지 않아도 되고(패키지 규칙), 쿼리도 하나 줄어요
     * saveAndFlush: INSERT를 지금 바로 보내요. 같은 책을 동시에 두 번 누르면 UQ(member_id, isbn13)에
     *   여기서 걸려서 DataIntegrityViolationException이 나요 → ReadingLogService가 409로 바꿔요
     */
    public MyReadingLogResponse insert(Long memberId, String isbn13, int rating, String review, LocalDateTime now) {
        Member member = entityManager.getReference(Member.class, memberId);
        ReadingLog saved = readingLogRepository.saveAndFlush(ReadingLog.create(member, isbn13, rating, review, now));
        return MyReadingLogResponse.from(saved);
    }

    /*
     * LOG-03 고치기. rating == null 이면 별점은 그대로, reviewSent == false 면 리뷰는 그대로
     * 엔티티 값을 바꾸기만 하면 트랜잭션 끝에 JPA가 UPDATE를 보내요 (변경 감지)
     */
    public MyReadingLogResponse update(Long memberId, Long logId, Integer rating, boolean reviewSent, String review,
            LocalDateTime now) {
        ReadingLog log = findMine(memberId, logId);
        if (rating != null) {
            log.changeRating(rating, now);
        }
        if (reviewSent) {
            log.changeReview(review, now);
        }
        return MyReadingLogResponse.from(log);
    }

    /* LOG-04 서재에서 빼기 (별점·리뷰가 한 줄이라 같이 지워짐) */
    public void delete(Long memberId, Long logId) {
        readingLogRepository.delete(findMine(memberId, logId));
    }

    /* 내 기록만. 없는 번호와 남의 번호를 똑같이 404로 → 남의 기록 번호가 있는지도 알 수 없게 */
    private ReadingLog findMine(Long memberId, Long logId) {
        return readingLogRepository.findByIdAndMemberId(logId, memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
    }
}