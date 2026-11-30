package com.mercury.backend.library.dto;

import java.util.List;

import com.mercury.backend.library.domain.Library;
import com.mercury.backend.library.domain.LibraryCodeLink;
import com.mercury.backend.library.domain.LibraryHours;

/*
 * [8.2] 관리자 도서관 상세에 필요한 것 묶음 (API-ADM-06·07·08·09가 같이 돌려줌)
 * 서비스는 엔티티를 모아서 주기만 하고, JSON 모양은 admin/dto/AdminLibraryDetailResponse가 정해요
 * (library 패키지가 admin 패키지를 모르게 → 화살표가 admin → library 한 방향)
 */
public record LibraryAdminView(Library library, List<LibraryHours> hours, List<LibraryCodeLink> codeLinks) {
}
