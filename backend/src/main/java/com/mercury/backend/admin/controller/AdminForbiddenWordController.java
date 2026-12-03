package com.mercury.backend.admin.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.mercury.backend.admin.dto.AdminForbiddenWordResponse;
import com.mercury.backend.global.common.ApiResponse;
import com.mercury.backend.global.common.PageResponse;
import com.mercury.backend.readinglog.dto.ForbiddenWordRequest;
import com.mercury.backend.readinglog.service.ForbiddenWordAdminService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/* [8.3] 관리자 금칙어 A5 (API-ADM-21). 고치기(PATCH)는 없어요: 지우고 다시 넣기 */
@RestController
@RequiredArgsConstructor
public class AdminForbiddenWordController {

    private final ForbiddenWordAdminService forbiddenWordAdminService;

    /* GET /api/admin/forbidden-words?keyword=&page=0&size=20 */
    @GetMapping("/api/admin/forbidden-words")
    public ApiResponse<PageResponse<AdminForbiddenWordResponse>> search(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(PageResponse.of(
                forbiddenWordAdminService.search(keyword, page, size).map(AdminForbiddenWordResponse::from)));
    }

    /* POST /api/admin/forbidden-words { "word": "…" } → 201 (이미 있으면 409 DUPLICATED) */
    @PostMapping("/api/admin/forbidden-words")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<AdminForbiddenWordResponse> add(@Valid @RequestBody ForbiddenWordRequest request,
            @AuthenticationPrincipal Long adminId) {
        return ApiResponse.ok(AdminForbiddenWordResponse.from(forbiddenWordAdminService.add(request.word(), adminId)));
    }

    /* DELETE /api/admin/forbidden-words/{id} */
    @DeleteMapping("/api/admin/forbidden-words/{id}")
    public ApiResponse<Void> delete(@PathVariable Integer id) {
        forbiddenWordAdminService.delete(id);
        return ApiResponse.ok(null);
    }
}
