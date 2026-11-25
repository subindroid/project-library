package com.mercury.backend.book.service;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mercury.backend.book.domain.TodayBook;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;

/*
 * [6.6] today_book에 한 줄 넣기 (짧은 트랜잭션)
 *
 * 왜 repository.save()가 아니라 entityManager.persist()?
 *   기본 키를 우리가 넣는 엔티티(TodayBook의 pickDate)는 save()가 "이미 있을지도" 하고 merge를 해요.
 *   merge는 먼저 SELECT 해 보고, 그사이 다른 요청이 오늘 줄을 넣었으면 INSERT 대신 UPDATE로
 *   남의 책을 덮어쓸 수 있어요. persist()는 늘 INSERT라서, 이미 있으면 기본 키에 걸려 실패해요
 *   → 실패하면 TodayBookService가 "먼저 들어간 줄"을 다시 읽어서 써요 (모두 같은 책)
 * 기본 키 충돌은 트랜잭션이 끝날 때(커밋) 나고, 스프링이 DataIntegrityViolationException으로 바꿔 줘요
 */
@Service
@RequiredArgsConstructor
public class TodayBookWriter {

    private final EntityManager entityManager;

    @Transactional
    public void insert(LocalDate pickDate, String isbn13, LocalDateTime now) {
        entityManager.persist(TodayBook.of(pickDate, isbn13, now));
    }
}
