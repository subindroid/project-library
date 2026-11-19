package com.mercury.backend.member.domain;

import java.time.LocalDateTime;

import com.mercury.backend.library.domain.Library;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/*
 * favorite_library: 즐겨찾기 도서관 (ERD v9 4-8)
 * - 회원 한 명 × 도서관 하나 = 한 줄. (member_id, library_id) UQ라 같은 도서관 두 번은 안 들어감
 * - 회원은 번호(memberId)만 들고 있음: 로그인 세션에서 꺼낸 번호를 그대로 넣으면 돼서 회원 엔티티를 안 읽어도 됨
 * - 도서관은 엔티티로 연결(@ManyToOne): 목록에서 이름·주소를 같이 보여 줘야 해서
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FavoriteLibrary {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long memberId;

    @ManyToOne(fetch = FetchType.LAZY)       // LAZY = 도서관 칸을 실제로 꺼낼 때 읽음
    @JoinColumn(name = "library_id")
    private Library library;

    private LocalDateTime createdAt;         // 즐겨찾기한 시각 (목록은 최근 것부터)

    public static FavoriteLibrary of(Long memberId, Library library, LocalDateTime now) {
        FavoriteLibrary f = new FavoriteLibrary();
        f.memberId = memberId;
        f.library = library;
        f.createdAt = now;
        return f;
    }
}